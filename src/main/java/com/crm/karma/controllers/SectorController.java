package com.crm.karma.controllers;

import com.crm.karma.models.Sector;
import com.crm.karma.requests.GetByIdsRequest;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.services.AuthenticatedUserService;
import com.crm.karma.services.SectorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
   * List all sectors of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @return A sector list or an empty list
   */
  @Operation(summary = "List all sectors of the authenticated account")
  @GetMapping("/list")
  public List<Sector> listSectors(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return sectorService.getAll(ownerId);
  }

  /**
   * List all active sectors of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @return A sector list with only active items or an empty list
   */
  @Operation(summary = "List all active sectors of the authenticated account")
  @GetMapping("/list-actives")
  public List<Sector> listActiveSectors(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return sectorService.getAllActive(ownerId);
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
  public Sector getSector(Authentication authentication, @PathVariable UUID sectorId) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return sectorService.getById(sectorId, ownerId);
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
  public List<Sector> listByIds(
    Authentication authentication,
    @RequestBody GetByIdsRequest getByIdsRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return sectorService.getByIds(getByIdsRequest.getIds(), ownerId);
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
  public UUID upsertSector(Authentication authentication, @RequestBody Sector sector) {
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
