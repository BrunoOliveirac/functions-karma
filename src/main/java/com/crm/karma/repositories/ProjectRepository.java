package com.crm.karma.repositories;

import com.crm.karma.models.Project;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<@NonNull Project, @NonNull UUID> {

  @Query(
    value = """
      SELECT p FROM Project p
      JOIN FETCH p.client c
      LEFT JOIN FETCH c.sector
      WHERE p.userId = :userId
        AND p.deletedAt IS NULL
        AND (:clientId IS NULL OR c.id = :clientId)
        AND (
          :query = ''
          OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%'))
        )
      ORDER BY p.name ASC
      """,
    countQuery = """
      SELECT COUNT(p) FROM Project p
      WHERE p.userId = :userId
        AND p.deletedAt IS NULL
        AND (:clientId IS NULL OR p.client.id = :clientId)
        AND (
          :query = ''
          OR LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%'))
        )
      """
  )
  Page<@NonNull Project> searchByUserId(
    @Param("userId") UUID userId,
    @Param("query") String query,
    @Param("clientId") UUID clientId,
    Pageable pageable
  );

  @EntityGraph(attributePaths = {"client", "client.sector"})
  List<Project> findAllByUserIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  @EntityGraph(attributePaths = {"client", "client.sector"})
  List<Project> findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  @EntityGraph(attributePaths = {"client", "client.sector"})
  Optional<Project> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  @EntityGraph(attributePaths = {"client", "client.sector"})
  List<Project> findAllByIdInAndUserIdAndDeletedAtIsNull(List<UUID> ids, UUID userId);
}
