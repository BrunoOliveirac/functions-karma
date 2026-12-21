package com.crm.karma.services;

import com.crm.karma.enums.ChatCloseReason;
import com.crm.karma.enums.TicketStatus;
import com.crm.karma.enums.UserType;
import com.crm.karma.exceptions.BusinessRuleException;
import com.crm.karma.exceptions.ConflictException;
import com.crm.karma.exceptions.ForbiddenActionException;
import com.crm.karma.exceptions.ResourceNotFoundException;
import com.crm.karma.models.Ticket;
import com.crm.karma.models.User;
import com.crm.karma.repositories.TicketRepository;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.requests.AddTicketRequest;
import com.crm.karma.requests.ListTicketsQueryRequest;
import com.crm.karma.responses.TicketCounts;
import com.crm.karma.responses.TicketListResponse;
import com.crm.karma.responses.TicketResponse;
import com.crm.karma.responses.TicketStreamEvent;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class TicketService {

  private static final Set<Integer> PAGE_SIZES = Set.of(3, 4, 5);
  private static final UUID EMPTY_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

  private final TicketSseHub ticketSseHub;
  private final UserRepository userRepository;
  private final TicketRepository ticketRepository;
  private final NotificationService notificationService;
  private final ChatService chatService;

  public TicketService(
    TicketSseHub ticketSseHub,
    UserRepository userRepository,
    TicketRepository ticketRepository,
    NotificationService notificationService,
    ChatService chatService
  ) {
    this.ticketSseHub = ticketSseHub;
    this.userRepository = userRepository;
    this.ticketRepository = ticketRepository;
    this.notificationService = notificationService;
    this.chatService = chatService;
  }

  /**
   * A search made of digits, optionally prefixed with #, is also the sequential code.
   * Leading zeros match the padded value shown in the panel, so 08 finds code 8.
   */
  private static Long codeQuery(String query) {
    String value = query.startsWith("#") ? query.substring(1).trim() : query;

    if (!value.matches("\\d+")) {
      return null;
    }

    try {
      return Long.valueOf(value);
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  /**
   * Calendar dates are inclusive. The query uses the start of the next day as an exclusive bound.
   * A missing zone stays on UTC so older clients keep the previous behavior.
   */
  private static ZoneId zone(String timeZone) {
    if (timeZone == null || timeZone.isBlank()) {
      return ZoneOffset.UTC;
    }

    try {
      return ZoneId.of(timeZone.trim());
    } catch (DateTimeException exception) {
      throw new BusinessRuleException("Invalid time zone");
    }
  }

  private static Instant startOfDay(LocalDate date, ZoneId zone) {
    return date.atStartOfDay(zone).toInstant();
  }

  /**
   * List tickets scoped to the authenticated actor.
   * Users and members see their own tickets. Support sees every open ticket
   * and their own in-progress, resolved, and cancelled tickets. Admins see all tickets.
   *
   * @param request Page, page size, and optional search, status, and date filters
   * @param actor   Authenticated user
   * @return The page plus totals used by the paginator
   */
  public TicketListResponse listTickets(ListTicketsQueryRequest request, User actor) {
    if (!PAGE_SIZES.contains(request.pageSize())) {
      throw new BusinessRuleException("Page size must be 3, 4 or 5");
    }

    int page = Math.max(request.page(), 1);
    String query = request.query() == null ? "" : request.query().trim();
    Long code = codeQuery(query);
    Scope scope = resolveListScope(actor, request.status());
    ZoneId zone = zone(request.timeZone());
    LocalDate from = request.startDate();
    LocalDate to = request.endDate();

    if (from != null && to != null && to.isBefore(from)) {
      LocalDate swap = from;
      from = to;
      to = swap;
    }

    Instant startDate = from == null ? Instant.EPOCH : startOfDay(from, zone);
    Instant endDate = to == null ? Instant.EPOCH : startOfDay(to.plusDays(1), zone);

    Page<@NonNull TicketResponse> result = ticketRepository.search(
      scope.userId() == null ? 0 : 1,
      scope.userId() == null ? EMPTY_ID : scope.userId(),
      scope.supportId() == null ? 0 : 1,
      scope.supportId() == null ? EMPTY_ID : scope.supportId(),
      scope.status() == null ? 0 : 1,
      scope.status() == null ? TicketStatus.OPEN : scope.status(),
      query,
      code == null ? 0 : 1,
      code == null ? 0L : code,
      from == null ? 0 : 1,
      startDate,
      to == null ? 0 : 1,
      endDate,
      PageRequest.of(page - 1, request.pageSize())
    );

    return new TicketListResponse(result.getContent(), result.getTotalPages(), result.getTotalElements());
  }

  /**
   * Card totals scoped to the authenticated actor.
   *
   * @param actor Authenticated user
   * @return Open, in progress, resolved, cancelled, and the sum of those four
   */
  public TicketCounts countTickets(User actor) {
    TicketCounts counts = switch (actor.getType()) {
      case USER, MEMBER -> ticketRepository.countForUser(actor.getId());
      case SUPPORT -> ticketRepository.countForSupport(actor.getId());
      case ADMIN -> ticketRepository.countAll();
    };

    return counts == null ? TicketCounts.empty() : counts;
  }

  /**
   * Every ticket visible to the authenticated actor, for spreadsheet export.
   *
   * @param actor Authenticated user
   * @return Visible tickets, newest first
   */
  public List<TicketResponse> listAll(User actor) {
    ScopeIds scope = resolveVisibilityScope(actor);

    return map(ticketRepository.findVisible(
      scope.userId() == null ? 0 : 1,
      scope.userId() == null ? EMPTY_ID : scope.userId(),
      scope.supportId() == null ? 0 : 1,
      scope.supportId() == null ? EMPTY_ID : scope.supportId()
    ));
  }

  /**
   * Visible tickets selected by ID for the authenticated actor, for spreadsheet export.
   *
   * @param actor Authenticated user
   * @param ids   Selected ticket IDs
   * @return Matching visible tickets, newest first
   */
  public List<TicketResponse> listByIds(User actor, List<UUID> ids) {
    if (ids == null || ids.isEmpty()) {
      return List.of();
    }

    ScopeIds scope = resolveVisibilityScope(actor);

    return map(ticketRepository.findVisibleByIds(
      ids,
      scope.userId() == null ? 0 : 1,
      scope.userId() == null ? EMPTY_ID : scope.userId(),
      scope.supportId() == null ? 0 : 1,
      scope.supportId() == null ? EMPTY_ID : scope.supportId()
    ));
  }

  /**
   * Create a new ticket owned by the authenticated user.
   *
   * @param addTicketRequest Ticket title and description
   * @param owner            Authenticated user creating the ticket
   */
  @Transactional
  public void add(AddTicketRequest addTicketRequest, User owner) {
    Ticket ticket = Ticket.builder()
      .title(addTicketRequest.title())
      .description(addTicketRequest.description())
      .status(TicketStatus.OPEN)
      .user(owner)
      .build();

    ticketRepository.save(ticket);
    publish(ticket, null);
  }

  /**
   * Support takes ownership of an {@link TicketStatus#OPEN} ticket.
   * Transitions the ticket from {@code OPEN} to {@code IN_PROGRESS}.
   *
   * @param ticketId Ticket UUID
   * @param support  Authenticated support user
   * @throws ForbiddenActionException  403 if actor is not SUPPORT
   * @throws ResourceNotFoundException 404 if ticket not found
   * @throws ConflictException         409 if ticket is not OPEN
   */
  @Transactional
  public void acceptTicket(UUID ticketId, User support) {
    if (support == null || support.getType() != UserType.SUPPORT) {
      throw new ForbiddenActionException("Only support users can accept tickets");
    }

    Ticket ticket = ticketRepository.findById(ticketId)
      .orElseThrow(() -> new ResourceNotFoundException("Ticket not found!"));

    if (ticket.getStatus() != TicketStatus.OPEN || ticket.getSupport() != null) {
      throw new ConflictException("Only open tickets can be accepted");
    }

    TicketStatus previousStatus = ticket.getStatus();
    ticket.setSupport(support);
    ticket.setAcceptedAt(Instant.now());
    ticket.setStatus(TicketStatus.IN_PROGRESS);

    ticketRepository.save(ticket);
    chatService.createTicketChat(ticket, support);
    publish(ticket, previousStatus);
    notifyTicketStatusChange(ticket, support, previousStatus);
  }

  /**
   * Resolve or cancel a ticket after validating actor ownership/assignment and state machine transitions.
   *
   * @param ticketId Ticket UUID
   * @param status   Target terminal status ({@link TicketStatus#RESOLVED} or {@link TicketStatus#CANCELLED})
   * @param actor    Authenticated user performing the transition
   * @throws BusinessRuleException     400 for invalid target status
   * @throws ForbiddenActionException  403 if actor is not permitted
   * @throws ResourceNotFoundException 404 if ticket not found
   * @throws ConflictException         409 if state transition is invalid
   */
  @Transactional
  public void finalizeTicket(UUID ticketId, TicketStatus status, User actor) {
    if (status != TicketStatus.RESOLVED && status != TicketStatus.CANCELLED) {
      throw new BusinessRuleException("Invalid target ticket status");
    }

    Ticket ticket = ticketRepository.findById(ticketId)
      .orElseThrow(() -> new ResourceNotFoundException("Ticket not found!"));

    assertCanFinalize(ticket, actor);
    assertValidFinalizationTransition(ticket.getStatus(), status);

    TicketStatus previousStatus = ticket.getStatus();
    ticket.setFinishedAt(Instant.now());
    ticket.setStatus(status);

    ticketRepository.save(ticket);

    ChatCloseReason closeReason = status == TicketStatus.CANCELLED
      ? ChatCloseReason.MANUAL_CANCELLED
      : ChatCloseReason.MANUAL_RESOLVED;

    chatService.closeTicketChat(ticket, actor, closeReason);
    publish(ticket, previousStatus);
    notifyTicketStatusChange(ticket, actor, previousStatus);
  }

  @Transactional
  public void finalizeTicketByInactivity(UUID ticketId) {
    Ticket ticket = ticketRepository.findById(ticketId)
      .orElseThrow(() -> new ResourceNotFoundException("Ticket not found!"));

    if (ticket.getStatus() != TicketStatus.IN_PROGRESS) {
      return;
    }

    TicketStatus previousStatus = ticket.getStatus();
    ticket.setFinishedAt(Instant.now());
    ticket.setStatus(TicketStatus.RESOLVED);

    ticketRepository.save(ticket);
    chatService.closeTicketChat(ticket, null, ChatCloseReason.AUTO_INACTIVITY);
    publish(ticket, previousStatus);
  }

  private void assertCanFinalize(Ticket ticket, User actor) {
    if (actor == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized");
    }

    boolean isOwner = (actor.getType() == UserType.USER || actor.getType() == UserType.MEMBER)
      && ticket.getUser() != null
      && actor.getId().equals(ticket.getUser().getId());

    boolean isAssignedSupport = actor.getType() == UserType.SUPPORT
      && ticket.getSupport() != null
      && actor.getId().equals(ticket.getSupport().getId());

    if (!isOwner && !isAssignedSupport) {
      throw new ForbiddenActionException("You are not allowed to modify this ticket");
    }
  }

  private void assertValidFinalizationTransition(TicketStatus currentStatus, TicketStatus targetStatus) {
    if (currentStatus == TicketStatus.IN_PROGRESS) return;

    if (currentStatus == TicketStatus.OPEN && targetStatus == TicketStatus.CANCELLED) {
      return;
    }

    throw new ConflictException(
      "Cannot transition ticket from " + currentStatus + " to " + targetStatus
    );
  }

  /**
   * Notify the counterparty when a ticket status changes:
   * - Support changes status -> notify ticket creator.
   * - User/member resolves or cancels an IN_PROGRESS ticket -> notify assigned support.
   */
  private void notifyTicketStatusChange(Ticket ticket, User actor, TicketStatus previousStatus) {
    if (actor == null || previousStatus == ticket.getStatus()) {
      return;
    }

    if (actor.getType() == UserType.SUPPORT) {
      User recipient = ticket.getUser();

      if (recipient == null || actor.getId().equals(recipient.getId())) {
        return;
      }

      String code = switch (ticket.getStatus()) {
        case IN_PROGRESS -> "ticket_accepted";
        case RESOLVED -> "ticket_resolved";
        case CANCELLED -> "ticket_cancelled";
        default -> null;
      };

      if (code != null) {
        notificationService.add(
          code,
          "ticket",
          actor,
          recipient,
          ticket.getId(),
          ticket.getTitle()
        );
      }

      return;
    }

    if (
      (actor.getType() == UserType.USER || actor.getType() == UserType.MEMBER)
        && previousStatus == TicketStatus.IN_PROGRESS
        && ticket.getSupport() != null
        && !actor.getId().equals(ticket.getSupport().getId())
    ) {
      String code = switch (ticket.getStatus()) {
        case RESOLVED -> "ticket_resolved_by_user";
        case CANCELLED -> "ticket_cancelled_by_user";
        default -> null;
      };

      if (code != null) {
        notificationService.add(
          code,
          "ticket",
          actor,
          ticket.getSupport(),
          ticket.getId(),
          ticket.getTitle()
        );
      }
    }
  }

  private Scope resolveListScope(User actor, TicketStatus status) {
    return switch (actor.getType()) {
      case USER, MEMBER -> new Scope(actor.getId(), null, status);
      case SUPPORT -> (status == null || status == TicketStatus.OPEN)
        ? new Scope(null, null, TicketStatus.OPEN)
        : new Scope(null, actor.getId(), status);
      case ADMIN -> new Scope(null, null, status);
    };
  }

  private ScopeIds resolveVisibilityScope(User actor) {
    return switch (actor.getType()) {
      case USER, MEMBER -> new ScopeIds(actor.getId(), null);
      case SUPPORT -> new ScopeIds(null, actor.getId());
      case ADMIN -> new ScopeIds(null, null);
    };
  }

  private void publish(Ticket ticket, TicketStatus previousStatus) {
    TicketStreamEvent event = new TicketStreamEvent(TicketResponse.from(ticket), previousStatus);
    UUID ownerId = ticket.getUser().getId();
    ticketSseHub.publish(ownerId, event);

    boolean broadcastSupports = previousStatus == null
      || previousStatus == TicketStatus.OPEN
      || ticket.getStatus() == TicketStatus.OPEN;

    if (broadcastSupports) {
      for (User support : userRepository.findAllByTypeAndDeletedAtIsNullOrderByNameAsc(UserType.SUPPORT)) {
        if (support.getId().equals(ownerId)) {
          continue;
        }

        ticketSseHub.publish(support.getId(), event);
      }

      return;
    }

    if (ticket.getSupport() != null && !ticket.getSupport().getId().equals(ownerId)) {
      ticketSseHub.publish(ticket.getSupport().getId(), event);
    }
  }

  private List<TicketResponse> map(List<Ticket> tickets) {
    return tickets.stream()
      .map(TicketResponse::from)
      .sorted(Comparator.comparing(
        TicketResponse::createdAt,
        Comparator.nullsLast(Comparator.reverseOrder())
      ))
      .toList();
  }

  private record Scope(UUID userId, UUID supportId, TicketStatus status) {
  }

  private record ScopeIds(UUID userId, UUID supportId) {
  }
}
