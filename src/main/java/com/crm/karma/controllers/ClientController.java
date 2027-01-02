package com.crm.karma.controllers;

import com.crm.karma.requests.CheckEmailRequest;
import com.crm.karma.requests.GetByIdsRequest;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.requests.UpsertClientRequest;
import com.crm.karma.responses.ClientResponse;
import com.crm.karma.responses.PaginatedResponse;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.services.AuthenticatedUserService;
import com.crm.karma.services.ClientService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/clients")
@PreAuthorize("hasAnyRole('USER', 'MEMBER')")
@Tag(name = "Clients")
public class ClientController {

  private final ClientService clientService;
  private final AuthenticatedUserService authenticatedUserService;

  public ClientController(
    ClientService clientService,
    AuthenticatedUserService authenticatedUserService
  ) {
    this.clientService = clientService;
    this.authenticatedUserService = authenticatedUserService;
  }

  /**
   * List paginated clients of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @param page           1-based page number
   * @param pageSize       Items per page
   * @param query          Optional search term applied to name, e-mail, and notes
   * @param favorite       Optional favorite filter
   * @return A paginated client list
   */
  @Operation(summary = "List paginated clients of the authenticated account")
  @GetMapping("/list")
  public PaginatedResponse<ClientResponse> listClients(
    Authentication authentication,
    @RequestParam(defaultValue = "1") int page,
    @RequestParam(defaultValue = "10") int pageSize,
    @RequestParam(defaultValue = "") String query,
    @RequestParam(required = false) Boolean favorite
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    Pageable pageable = PaginatedQueryRequest.toPageable(page, pageSize);

    return PaginatedResponse.from(
      clientService.getAllPaginated(ownerId, query, favorite, pageable),
      ClientResponse::from
    );
  }

  /**
   * List all clients of the authenticated user account without pagination.
   *
   * @param authentication Spring Security authentication
   * @return A client list or an empty list
   */
  @Operation(summary = "List all clients of the authenticated account")
  @GetMapping("/list-all")
  public List<ClientResponse> listAllClients(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return clientService.getAll(ownerId).stream()
      .map(ClientResponse::from)
      .toList();
  }

  /**
   * Get a specific client owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param clientId       Client ID to retrieve
   * @return The owned client
   */
  @Operation(summary = "Get a specific client")
  @GetMapping("/{clientId}")
  public ClientResponse getClient(Authentication authentication, @PathVariable UUID clientId) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return ClientResponse.from(clientService.getById(clientId, ownerId));
  }

  /**
   * List specific clients owned by the authenticated user.
   *
   * @param authentication  Spring Security authentication
   * @param getByIdsRequest ID list
   * @return List of owned matching clients
   */
  @Operation(summary = "List specific clients")
  @PostMapping("/list-by-ids")
  public List<ClientResponse> listByIds(
    Authentication authentication,
    @Valid @RequestBody GetByIdsRequest getByIdsRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return clientService.getByIds(getByIdsRequest.getIds(), ownerId).stream()
      .map(ClientResponse::from)
      .toList();
  }

  /**
   * Create or update a client belonging to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param client         The client payload to create or update
   * @return Client ID created or updated
   */
  @Operation(summary = "Create or edit a client")
  @PostMapping("/upsert")
  public UUID upsertClient(
    Authentication authentication,
    @Valid @RequestBody UpsertClientRequest client
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return clientService.save(client, ownerId);
  }

  /**
   * Favorite or unfavorite a client owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param clientId       Client ID
   * @param favorite       New favorite value
   * @return Status OK when update succeeds
   */
  @Operation(summary = "Favorite a specific client")
  @PatchMapping("/favorite/{clientId}")
  public StatusResponse toggleFavoriteClient(
    Authentication authentication,
    @PathVariable UUID clientId,
    @RequestBody Boolean favorite
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    clientService.toggleFavorite(clientId, favorite, ownerId);
    return new StatusResponse("OK");
  }

  /**
   * Logically delete a client owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param clientId       Client ID to delete
   * @return Status OK when deletion succeeds
   */
  @Operation(summary = "Delete logically a specific client")
  @DeleteMapping("/delete/{clientId}")
  public StatusResponse deleteClient(
    Authentication authentication,
    @PathVariable UUID clientId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    clientService.delete(clientId, ownerId);
    return new StatusResponse("OK");
  }

  /**
   * Verify if an e-mail is already registered among the authenticated user's clients.
   *
   * @param authentication    Spring Security authentication
   * @param checkEmailRequest Object with the e-mail to check
   * @return {@code true} when the e-mail is available
   */
  @Operation(summary = "Verify the availability of an e-mail address")
  @PostMapping("/check-email")
  public Boolean checkEmail(
    Authentication authentication,
    @Valid @RequestBody CheckEmailRequest checkEmailRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return clientService.checkEmail(checkEmailRequest.getEmail(), ownerId);
  }
}
