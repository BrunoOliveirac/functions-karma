package com.crm.karma.repositories;

import com.crm.karma.models.Sector;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SectorRepository extends JpaRepository<@NonNull Sector, @NonNull UUID> {

  @Query(
    """
      SELECT s FROM Sector s
      WHERE s.userId = :userId
        AND s.deletedAt IS NULL
        AND (
          :query = ''
          OR LOWER(s.name) LIKE LOWER(CONCAT('%', :query, '%'))
        )
      ORDER BY s.name ASC
      """
  )
  Page<@NonNull Sector> searchByUserId(
    @Param("userId") UUID userId,
    @Param("query") String query,
    Pageable pageable
  );

  List<Sector> findAllByUserIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  List<Sector> findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  Optional<Sector> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  List<Sector> findAllByIdInAndUserIdAndDeletedAtIsNull(List<UUID> ids, UUID userId);
}
