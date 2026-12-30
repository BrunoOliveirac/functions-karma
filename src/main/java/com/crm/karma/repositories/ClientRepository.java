package com.crm.karma.repositories;

import com.crm.karma.models.Client;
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
public interface ClientRepository extends JpaRepository<@NonNull Client, @NonNull UUID> {

  @Query(
    value = """
      SELECT c FROM Client c
      LEFT JOIN FETCH c.sector
      WHERE c.userId = :userId
        AND c.deletedAt IS NULL
        AND (:favorite IS NULL OR c.favorite = :favorite)
        AND (
          :query = ''
          OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%'))
          OR LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%'))
          OR (c.notes IS NOT NULL AND LOWER(c.notes) LIKE LOWER(CONCAT('%', :query, '%')))
        )
      ORDER BY c.name ASC
      """,
    countQuery = """
      SELECT COUNT(c) FROM Client c
      WHERE c.userId = :userId
        AND c.deletedAt IS NULL
        AND (:favorite IS NULL OR c.favorite = :favorite)
        AND (
          :query = ''
          OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%'))
          OR LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%'))
          OR (c.notes IS NOT NULL AND LOWER(c.notes) LIKE LOWER(CONCAT('%', :query, '%')))
        )
      """
  )
  Page<@NonNull Client> searchByUserId(
    @Param("userId") UUID userId,
    @Param("query") String query,
    @Param("favorite") Boolean favorite,
    Pageable pageable
  );

  @EntityGraph(attributePaths = {"sector"})
  List<Client> findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  @EntityGraph(attributePaths = {"sector"})
  Optional<Client> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  @EntityGraph(attributePaths = {"sector"})
  List<Client> findAllByIdInAndUserIdAndDeletedAtIsNull(List<UUID> ids, UUID userId);

  Optional<Client> findByUserIdAndEmailAndDeletedAtIsNull(UUID userId, String email);
}
