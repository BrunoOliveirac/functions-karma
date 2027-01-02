package com.crm.karma.controllers;

import com.crm.karma.requests.GetByIdsRequest;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.requests.UpsertSectorRequest;
import com.crm.karma.responses.PaginatedResponse;
import com.crm.karma.responses.SectorResponse;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.services.AuthenticatedUserService;
import com.crm.karma.services.SectorService;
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
@RequestMapping("/sectors")
@PreAuthorize("hasAnyRole('USER', 'MEMBER')")
@Tag(name = "Sectors")
public class SectorController {

  private final SectorService sectorService;
  private final AuthenticatedUserService authenticatedUserService;

  public SectorController(
    SectorService sectorService,
    AuthenticatedUserService authenticatedUserService
  ) {
    this.sectorService = sectorService;
    this.authenticatedUserService = authenticatedUserService;
  }

  /**
   * List paginated sectors of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @param page           1-based page number
   * @param pageSize       Items per page
   * @param query          Optional name search term
   * @return A paginated sector list
   */
  @Operation(summary = "List paginated sectors of the authenticated account")
  @GetMapping("/list")
  public PaginatedResponse<SectorResponse> listSectors(
    Authentication authentication,
    @RequestParam(defaultValue = "1") int page,
    @RequestParam(defaultValue = "10") int pageSize,
    @RequestParam(defaultValue = "") String query
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    Pageable pageable = PaginatedQueryRequest.toPageable(page, pageSize);

    return PaginatedResponse.from(
      sectorService.getAllPaginated(ownerId, query, pageable),
      SectorResponse::from
    );
  }

  /**
   * List all sectors of the authenticated user account without pagination.
   *
   * @param authentication Spring Security authentication
   * @return A sector list or an empty list
   */
  @Operation(summary = "List all sectors of the authenticated account")
  @GetMapping("/list-all")
  public List<SectorResponse> listAllSectors(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return sectorService.getAll(ownerId).stream()
      .map(SectorResponse::from)
      .toList();
  }

  /**
   * List all active sectors of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @return A sector list with only active items or an empty list
   */
  @Operation(summary = "List all active sectors of the authenticated account")
  @GetMapping("/list-actives")
  public List<SectorResponse> listActiveSectors(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return sectorService.getAllActive(ownerId).stream()
      .map(SectorResponse::from)
      .toList();
  }

  /**
   * Get a specific sector owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param sectorId       Sector ID to retrieve
   * @return The owned sector
   */
  @Operation(summary = "Get a specific sector")
  @GetMapping("/{sectorId}")
  public SectorResponse getSector(Authentication authentication, @PathVariable UUID sectorId) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return SectorResponse.from(sectorService.getById(sectorId, ownerId));
  }

  /**
   * List specific sectors owned by the authenticated user.
   *
   * @param authentication  Spring Security authentication
   * @param getByIdsRequest ID list
   * @return List of owned matching sectors
   */
  @Operation(summary = "List specific sectors")
  @PostMapping("/list-by-ids")
  public List<SectorResponse> listByIds(
    Authentication authentication,
    @Valid @RequestBody GetByIdsRequest getByIdsRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return sectorService.getByIds(getByIdsRequest.getIds(), ownerId).stream()
      .map(SectorResponse::from)
      .toList();
  }

  /**
   * Create or update a sector belonging to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param sector         The sector payload to create or update
   * @return Sector ID created or updated
   */
  @Operation(summary = "Create or edit a sector")
  @PostMapping("/upsert")
  public UUID upsertSector(
    Authentication authentication,
    @Valid @RequestBody UpsertSectorRequest sector
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return sectorService.save(sector, ownerId);
  }

  /**
   * Logically delete a sector owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param sectorId       Sector ID to delete
   * @return OK status when deletion succeeds
   */
  @Operation(summary = "Delete logically a specific sector")
  @DeleteMapping("/delete/{sectorId}")
  public StatusResponse deleteSector(
    Authentication authentication,
    @PathVariable UUID sectorId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    sectorService.delete(sectorId, ownerId);
    return new StatusResponse("OK");
  }
}
