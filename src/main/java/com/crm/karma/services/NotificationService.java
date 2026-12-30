package com.crm.karma.services;

import com.crm.karma.exceptions.ResourceNotFoundException;
import com.crm.karma.models.Notification;
import com.crm.karma.models.User;
import com.crm.karma.repositories.NotificationRepository;
import com.crm.karma.responses.LatestNotificationsResponse;
import com.crm.karma.responses.NotificationCounts;
import com.crm.karma.responses.NotificationListResponse;
import com.crm.karma.responses.NotificationResponse;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationService {

  private final NotificationRepository notificationRepository;
  private final NotificationSseHub notificationSseHub;

  public NotificationService(
    NotificationRepository notificationRepository,
    NotificationSseHub notificationSseHub
  ) {
    this.notificationRepository = notificationRepository;
    this.notificationSseHub = notificationSseHub;
  }

  public LatestNotificationsResponse listLatest(UUID userId) {
    List<Notification> latest = notificationRepository
      .findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
        userId,
        PageRequest.of(0, 3)
      );

    boolean hasUnreadInLatest = latest.stream().anyMatch(notification -> !notification.isRead());

    boolean hasUnreadNotifications = hasUnreadInLatest
      || (
      latest.size() == 3
        && notificationRepository.existsByUserIdAndDeletedAtIsNullAndReadAtIsNull(userId)
    );

    List<NotificationResponse> responses = latest.stream()
      .map(NotificationResponse::from)
      .toList();

    return new LatestNotificationsResponse(responses, hasUnreadNotifications);
  }

  public NotificationListResponse list(
    UUID userId,
    String cursor,
    int pageSize,
    String query,
    String status
  ) {
    int normalizedSize = Math.min(Math.max(pageSize <= 0 ? 10 : pageSize, 1), 100);
    String normalizedQuery = query == null ? "" : query.trim();
    String normalizedStatus = normalizeStatus(status);
    PageRequest fetchLimit = PageRequest.of(0, normalizedSize + 1);

    List<Notification> fetched = com.crm.karma.utils.CursorCodec.decode(cursor)
      .map(keyset -> notificationRepository.findOlderByUserId(
        userId,
        normalizedQuery,
        normalizedStatus,
        keyset.createdAt(),
        keyset.id(),
        fetchLimit
      ))
      .orElseGet(() -> notificationRepository.findLatestByUserId(
        userId,
        normalizedQuery,
        normalizedStatus,
        fetchLimit
      ));

    boolean hasMore = fetched.size() > normalizedSize;
    List<Notification> slice = hasMore ? fetched.subList(0, normalizedSize) : fetched;

    String nextCursor = null;
    if (hasMore && !slice.isEmpty()) {
      Notification oldest = slice.get(slice.size() - 1);
      nextCursor = com.crm.karma.utils.CursorCodec.encode(oldest.getCreatedAt(), oldest.getId());
    }

    NotificationCounts counts = notificationRepository.countByUserIdAndQuery(userId, normalizedQuery);

    if (counts == null) {
      counts = new NotificationCounts(0, 0, 0);
    }

    List<NotificationResponse> responses = slice.stream()
      .map(NotificationResponse::from)
      .toList();

    return new NotificationListResponse(responses, hasMore, nextCursor, counts);
  }

  private String normalizeStatus(String status) {
    if (status == null) return "all";

    return switch (status.toLowerCase()) {
      case "unread", "read" -> status.toLowerCase();
      default -> "all";
    };
  }

  @Transactional
  public void add(
    String code,
    String type,
    User actor,
    User user,
    UUID referenceId,
    String referenceLabel
  ) {
    Notification notification = Notification
      .builder()
      .code(code)
      .type(type)
      .actor(actor)
      .user(user)
      .referenceId(referenceId)
      .referenceLabel(referenceLabel)
      .build();

    notificationRepository.save(notification);
    notificationSseHub.publishCreated(user.getId());
  }

  @Transactional
  public void saveAll(List<Notification> notifications) {
    notificationRepository.saveAll(notifications);

    notifications.stream()
      .map(notification -> notification.getUser().getId())
      .distinct()
      .forEach(notificationSseHub::publishCreated);
  }

  /**
   * Mark a single notification owned by {@code userId} as read.
   *
   * @param notificationId Notification UUID
   * @param userId         Authenticated recipient UUID
   * @throws ResourceNotFoundException 404 Not Found when not found or owned by another user
   */
  @Transactional
  public void markNotificationAsRead(UUID notificationId, UUID userId) {
    Notification notification = notificationRepository
      .findByIdAndUserIdAndDeletedAtIsNull(notificationId, userId)
      .orElseThrow(() -> new ResourceNotFoundException("Notification not found!"));

    if (!notification.isRead()) {
      notification.setReadAt(Instant.now());
      notificationRepository.save(notification);
    }
  }

  /**
   * Mark all unread notifications owned by {@code userId} as read in a single batch UPDATE.
   *
   * @param userId Authenticated recipient UUID
   */
  @Transactional
  public void markAllNotificationAsRead(UUID userId) {
    notificationRepository.markAllAsReadByUserId(userId, Instant.now());
  }

  /**
   * Soft-delete a notification owned by {@code userId}.
   *
   * @param notificationId Notification UUID
   * @param userId         Authenticated recipient UUID
   * @throws ResourceNotFoundException 404 Not Found when not found or owned by another user
   */
  @Transactional
  public void delete(UUID notificationId, UUID userId) {
    Notification notification = notificationRepository
      .findByIdAndUserIdAndDeletedAtIsNull(notificationId, userId)
      .orElseThrow(() -> new ResourceNotFoundException("Notification not found!"));

    notification.setDeletedAt(Instant.now());
    notificationRepository.save(notification);
  }
}
