package com.crm.karma.responses;

import com.crm.karma.models.Notification;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Public notification representation returned by API endpoints.
 */
@Schema(description = "Notification details")
public record NotificationResponse(
  @Schema(description = "Notification ID")
  UUID id,

  @Schema(description = "Internationalization code used to identify the message")
  String code,

  @Schema(description = "Notification type/origin (project, system, user)")
  String type,

  @Schema(description = "Referenced document ID")
  UUID referenceId,

  @Schema(description = "Referenced document label")
  String referenceLabel,

  @Schema(description = "Whether the recipient has read the notification")
  Boolean read,

  @Schema(description = "Moment when the recipient read the notification")
  Instant readAt,

  @Schema(description = "Recipient user")
  UserResponse user,

  @Schema(description = "User who triggered the notification")
  UserResponse actor,

  @Schema(description = "Active status of the notification")
  Boolean active,

  @Schema(description = "Creation date")
  Instant createdAt,

  @Schema(description = "Last update date")
  Instant updatedAt
) {

  /**
   * Maps a {@link Notification} entity to a {@link NotificationResponse}, or returns {@code null} when the input is {@code null}.
   *
   * @param notification Notification entity to map
   * @return Mapped {@link NotificationResponse}, or {@code null}
   */
  public static NotificationResponse from(Notification notification) {
    if (notification == null) {
      return null;
    }

    return new NotificationResponse(
      notification.getId(),
      notification.getCode(),
      notification.getType(),
      notification.getReferenceId(),
      notification.getReferenceLabel(),
      notification.isRead(),
      notification.getReadAt(),
      UserResponse.from(notification.getUser()),
      UserResponse.from(notification.getActor()),
      notification.getActive(),
      notification.getCreatedAt(),
      notification.getUpdatedAt()
    );
  }
}

