package com.crm.karma.repositories;

import com.crm.karma.models.Notification;
import com.crm.karma.responses.NotificationCounts;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<@NonNull Notification, @NonNull UUID> {

  List<Notification> findByUserId(UUID userId);

  /**
   * Marks all unread, non-deleted notifications of a user as read in a single UPDATE statement.
   *
   * @param userId Recipient user UUID
   * @param now    Read timestamp to apply
   * @return Number of updated rows
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
    """
      UPDATE Notification n
      SET n.readAt = :now
      WHERE n.user.id = :userId
        AND n.readAt IS NULL
        AND n.deletedAt IS NULL
      """
  )
  int markAllAsReadByUserId(@Param("userId") UUID userId, @Param("now") Instant now);

  Optional<Notification> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  @EntityGraph(attributePaths = {"user", "actor"})
  List<Notification> findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
    UUID userId,
    Pageable pageable
  );

  boolean existsByUserIdAndDeletedAtIsNullAndReadAtIsNull(UUID userId);

  @Query("""
    SELECT n FROM Notification n
    JOIN FETCH n.user u
    LEFT JOIN FETCH n.actor a
    WHERE u.id = :userId
      AND n.deletedAt IS NULL
      AND (
        :status = 'all'
        OR (:status = 'unread' AND n.readAt IS NULL)
        OR (:status = 'read' AND n.readAt IS NOT NULL)
      )
      AND (
        :query = ''
        OR LOWER(n.referenceLabel) LIKE LOWER(CONCAT('%', :query, '%'))
        OR LOWER(a.name) LIKE LOWER(CONCAT('%', :query, '%'))
      )
    ORDER BY n.createdAt DESC, n.id DESC
    """)
  List<Notification> findLatestByUserId(
    @Param("userId") UUID userId,
    @Param("query") String query,
    @Param("status") String status,
    Pageable pageable
  );

  @Query("""
    SELECT n FROM Notification n
    JOIN FETCH n.user u
    LEFT JOIN FETCH n.actor a
    WHERE u.id = :userId
      AND n.deletedAt IS NULL
      AND (
        :status = 'all'
        OR (:status = 'unread' AND n.readAt IS NULL)
        OR (:status = 'read' AND n.readAt IS NOT NULL)
      )
      AND (
        :query = ''
        OR LOWER(n.referenceLabel) LIKE LOWER(CONCAT('%', :query, '%'))
        OR LOWER(a.name) LIKE LOWER(CONCAT('%', :query, '%'))
      )
      AND (
        n.createdAt < :beforeCreatedAt
        OR (n.createdAt = :beforeCreatedAt AND n.id < :beforeId)
      )
    ORDER BY n.createdAt DESC, n.id DESC
    """)
  List<Notification> findOlderByUserId(
    @Param("userId") UUID userId,
    @Param("query") String query,
    @Param("status") String status,
    @Param("beforeCreatedAt") Instant beforeCreatedAt,
    @Param("beforeId") UUID beforeId,
    Pageable pageable
  );

  @Query(
    """
      SELECT new com.crm.karma.responses.NotificationCounts(
        COUNT(n),
        COALESCE(SUM(CASE WHEN n.readAt IS NULL THEN 1 ELSE 0 END), 0),
        COALESCE(SUM(CASE WHEN n.readAt IS NOT NULL THEN 1 ELSE 0 END), 0)
      )
      FROM Notification n
      LEFT JOIN n.actor a
      WHERE n.user.id = :userId
        AND n.deletedAt IS NULL
        AND (
          :query = ''
          OR LOWER(n.referenceLabel) LIKE LOWER(CONCAT('%', :query, '%'))
          OR LOWER(a.name) LIKE LOWER(CONCAT('%', :query, '%'))
        )
      """
  )
  NotificationCounts countByUserIdAndQuery(
    @Param("userId") UUID userId,
    @Param("query") String query
  );
}
