package com.crm.karma.services;

import com.crm.karma.models.Sector;
import com.crm.karma.repositories.SectorRepository;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.requests.UpsertSectorRequest;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for sector management scoped strictly to the owning user.
 */
@Service
@Transactional(readOnly = true)
public class SectorService {

  private final SectorRepository sectorRepository;

  public SectorService(SectorRepository sectorRepository) {
    this.sectorRepository = sectorRepository;
  }

  /**
   * List paginated non-deleted sectors owned by the given user.
   *
   * @param ownerId  Authenticated user's UUID
   * @param query    Optional name search term
   * @param pageable Pagination information
   * @return Page of matching sectors ordered by name
   */
  public Page<@NonNull Sector> getAllPaginated(
    UUID ownerId,
    String query,
    Pageable pageable
  ) {
    return sectorRepository.searchByUserId(
      ownerId,
      PaginatedQueryRequest.normalizeQuery(query),
      pageable
    );
  }

  /**
   * List all non-deleted sectors owned by the given user.
   *
   * @param ownerId Authenticated user's UUID
   * @return List of sectors ordered by name
   */
  public List<Sector> getAll(UUID ownerId) {
    return sectorRepository.findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(ownerId);
  }

  /**
   * List all active non-deleted sectors owned by the given user.
   *
   * @param ownerId Authenticated user's UUID
   * @return List of active sectors ordered by name
   */
  public List<Sector> getAllActive(UUID ownerId) {
    return sectorRepository.findAllByUserIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(ownerId);
  }

  /**
   * Find non-deleted sectors matching the provided IDs that belong to the given user.
   *
   * @param sectorIds Requested sector UUIDs
   * @param ownerId   Authenticated user's UUID
   * @return Matching owned sectors
   */
  public List<Sector> getByIds(List<UUID> sectorIds, UUID ownerId) {
    if (sectorIds == null || sectorIds.isEmpty()) {
      return List.of();
    }

    return sectorRepository.findAllByIdInAndUserIdAndDeletedAtIsNull(sectorIds, ownerId);
  }

  /**
   * Find a single non-deleted sector owned by the given user.
   *
   * @param sectorId Sector UUID
   * @param ownerId  Authenticated user's UUID
   * @return The owned sector
   * @throws ResponseStatusException 404 Not Found when the sector does not exist or belongs to another user
   */
  public Sector getById(UUID sectorId, UUID ownerId) {
    return sectorRepository.findByIdAndUserIdAndDeletedAtIsNull(sectorId, ownerId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sector not found!"));
  }

  /**
   * Create or update a sector belonging to the authenticated user.
   *
   * @param incoming Sector payload
   * @param ownerId  Authenticated user's UUID
   * @return Saved sector UUID
   * @throws ResponseStatusException 404 Not Found when updating a sector not owned by the user
   */
  @Transactional
  public UUID save(UpsertSectorRequest incoming, UUID ownerId) {
    Sector sector;

    if (incoming.id() != null) {
      sector = getById(incoming.id(), ownerId);
      sector.setName(incoming.name());

      if (incoming.active() != null) {
        sector.setActive(incoming.active());
      }
    } else {
      sector = Sector.builder()
        .name(incoming.name())
        .userId(ownerId)
        .active(incoming.active() != null ? incoming.active() : true)
        .build();
    }

    Sector savedSector = sectorRepository.save(sector);
    return savedSector.getId();
  }

  /**
   * Soft-delete a sector owned by the authenticated user.
   *
   * @param sectorId Sector UUID
   * @param ownerId  Authenticated user's UUID
   */
  @Transactional
  public void delete(UUID sectorId, UUID ownerId) {
    Sector sector = getById(sectorId, ownerId);
    sector.setDeletedAt(Instant.now());
    sectorRepository.save(sector);
  }
}
