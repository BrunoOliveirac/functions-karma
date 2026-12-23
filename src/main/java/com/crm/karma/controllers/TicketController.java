package com.crm.karma.controllers;

import com.crm.karma.enums.TicketStatus;
import com.crm.karma.models.User;
import com.crm.karma.requests.AcceptTicketRequest;
import com.crm.karma.requests.AddTicketRequest;
import com.crm.karma.requests.GetByIdsRequest;
import com.crm.karma.requests.ListTicketsQueryRequest;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.responses.TicketCounts;
import com.crm.karma.responses.TicketListResponse;
import com.crm.karma.responses.TicketResponse;
import com.crm.karma.services.AuthenticatedUserService;
import com.crm.karma.services.TicketService;
import com.crm.karma.services.TicketSseHub;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/tickets")
@Tag(name = "Tickets")
public class TicketController {

  private final TicketSseHub ticketSseHub;
  private final TicketService ticketService;
  private final AuthenticatedUserService authenticatedUserService;

  public TicketController(
    TicketSseHub ticketSseHub,
    TicketService ticketService,
    AuthenticatedUserService authenticatedUserService
  ) {
    this.ticketSseHub = ticketSseHub;
    this.ticketService = ticketService;
    this.authenticatedUserService = authenticatedUserService;
  }

  /**
   * List paginated tickets scoped to the authenticated user.
   *
   * @param authentication          Spring Security authentication
   * @param listTicketsQueryRequest Page, page size, and optional filters
   * @return The page plus the totals used by the paginator
   */
  @Operation(summary = "List paginated tickets")
  @GetMapping("/list")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'ADMIN', 'SUPPORT')")
  public TicketListResponse listTickets(
    Authentication authentication,
    ListTicketsQueryRequest listTicketsQueryRequest
  ) {
    User actor = authenticatedUserService.requireUser(authentication);
    return ticketService.listTickets(listTicketsQueryRequest, actor);
  }

  /**
   * Count tickets for the home cards, scoped to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @return Open, in progress, resolved, cancelled, and the sum of those four
   */
  @Operation(summary = "Count tickets for the home cards")
  @GetMapping("/counts")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'ADMIN', 'SUPPORT')")
  public TicketCounts countTickets(Authentication authentication) {
    User actor = authenticatedUserService.requireUser(authentication);
    return ticketService.countTickets(actor);
  }

  /**
   * List every ticket visible to the authenticated user, without pagination.
   *
   * @param authentication Spring Security authentication
   * @return Visible tickets, newest first
   */
  @Operation(summary = "List every visible ticket")
  @GetMapping("/list-all")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'ADMIN', 'SUPPORT')")
  public List<TicketResponse> listAll(Authentication authentication) {
    User actor = authenticatedUserService.requireUser(authentication);
    return ticketService.listAll(actor);
  }

  /**
   * List the visible tickets selected by ID for the authenticated user.
   *
   * @param authentication  Spring Security authentication
   * @param getByIdsRequest Selected ticket IDs
   * @return Matching visible tickets
   */
  @Operation(summary = "List visible tickets by id")
  @PostMapping("/list-by-ids")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'ADMIN', 'SUPPORT')")
  public List<TicketResponse> listByIds(
    Authentication authentication,
    @Valid @RequestBody GetByIdsRequest getByIdsRequest
  ) {
    User actor = authenticatedUserService.requireUser(authentication);
    return ticketService.listByIds(actor, getByIdsRequest.getIds());
  }

  /**
   * Open an SSE stream for the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @return Long-lived emitter scoped to the JWT subject
   */
  @Operation(summary = "Subscribe to ticket events of the logged user")
  @GetMapping(value = "stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'ADMIN', 'SUPPORT')")
  public SseEmitter streamTickets(Authentication authentication) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    return ticketSseHub.subscribe(userId);
  }

  /**
   * Add a new ticket owned by the authenticated user.
   *
   * @param authentication   Spring Security authentication
   * @param addTicketRequest Ticket title and description
   * @return Success status
   */
  @Operation(summary = "Add a new ticket")
  @PostMapping("/create")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER')")
  public StatusResponse create(
    Authentication authentication,
    @Valid @RequestBody AddTicketRequest addTicketRequest
  ) {
    User owner = authenticatedUserService.requireUser(authentication);
    ticketService.add(addTicketRequest, owner);
    return new StatusResponse("success");
  }

  /**
   * Support accepts an open ticket.
   *
   * @param authentication      Spring Security authentication
   * @param acceptTicketRequest Object with ticket ID
   * @return Success status
   */
  @Operation(summary = "Accept a user/member ticket")
  @PostMapping("/accept")
  @PreAuthorize("hasAnyRole('SUPPORT')")
  public StatusResponse accept(
    Authentication authentication,
    @Valid @RequestBody AcceptTicketRequest acceptTicketRequest
  ) {
    User support = authenticatedUserService.requireUser(authentication);
    ticketService.acceptTicket(acceptTicketRequest.ticketId(), support);
    return new StatusResponse("success");
  }

  /**
   * Owner or assigned support resolves an in-progress ticket.
   *
   * @param authentication Spring Security authentication
   * @param ticketId       Ticket ID
   * @return Success status
   */
  @Operation(summary = "Resolve a user/member ticket")
  @PostMapping("/resolve/{ticketId}")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'SUPPORT')")
  public StatusResponse resolve(
    Authentication authentication,
    @PathVariable UUID ticketId
  ) {
    User actor = authenticatedUserService.requireUser(authentication);
    ticketService.finalizeTicket(ticketId, TicketStatus.RESOLVED, actor);
    return new StatusResponse("success");
  }

  /**
   * Owner or assigned support cancels a ticket.
   *
   * @param authentication Spring Security authentication
   * @param ticketId       Ticket ID
   * @return Success status
   */
  @Operation(summary = "Cancel a user/member ticket")
  @PostMapping("/cancel/{ticketId}")
  @PreAuthorize("hasAnyRole('USER', 'MEMBER', 'SUPPORT')")
  public StatusResponse cancel(
    Authentication authentication,
    @PathVariable UUID ticketId
  ) {
    User actor = authenticatedUserService.requireUser(authentication);
    ticketService.finalizeTicket(ticketId, TicketStatus.CANCELLED, actor);
    return new StatusResponse("success");
  }
}
