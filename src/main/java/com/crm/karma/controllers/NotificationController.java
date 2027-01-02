package com.crm.karma.controllers;

import com.crm.karma.responses.LatestNotificationsResponse;
import com.crm.karma.responses.NotificationListResponse;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.services.AuthenticatedUserService;
import com.crm.karma.services.NotificationService;
import com.crm.karma.services.NotificationSseHub;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/notifications")
@PreAuthorize("hasAnyRole('MEMBER', 'USER', 'SUPPORT')")
@Tag(name = "Notification")
public class NotificationController {

  private final NotificationService notificationService;
  private final NotificationSseHub notificationSseHub;
  private final AuthenticatedUserService authenticatedUserService;

  public NotificationController(
    NotificationService notificationService,
    NotificationSseHub notificationSseHub,
    AuthenticatedUserService authenticatedUserService
  ) {
    this.notificationService = notificationService;
    this.notificationSseHub = notificationSseHub;
    this.authenticatedUserService = authenticatedUserService;
  }

  /**
   * List the latest notifications of the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @return Latest notifications plus unread flag
   */
  @Operation(summary = "List latest notifications of the authenticated user")
  @GetMapping("latest")
  public LatestNotificationsResponse listLatestNotifications(Authentication authentication) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    return notificationService.listLatest(userId);
  }

  /**
   * List notifications of the authenticated user with cursor pagination, search and status.
   *
   * @param authentication Spring Security authentication
   * @param cursor         Opaque cursor returned by the previous slice
   * @param pageSize       Notifications per slice
   * @param query          Search term applied to referenceLabel and actor name
   * @param status         Tab filter: all, unread or read
   * @return Cursor-paginated notifications plus tab counts
   */
  @Operation(summary = "List cursor-paginated notifications of the authenticated user")
  @GetMapping("list")
  public NotificationListResponse listNotifications(
    Authentication authentication,
    @RequestParam(required = false) String cursor,
    @RequestParam(defaultValue = "10") int pageSize,
    @RequestParam(defaultValue = "") String query,
    @RequestParam(defaultValue = "all") String status
  ) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    return notificationService.list(userId, cursor, pageSize, query, status);
  }

  /**
   * Open an SSE stream for the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @return Long-lived emitter scoped to the JWT subject
   */
  @Operation(summary = "Subscribe to notification events of the logged user")
  @GetMapping(value = "stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter streamNotifications(Authentication authentication) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    return notificationSseHub.subscribe(userId);
  }

  /**
   * Mark a notification owned by the authenticated user as read.
   *
   * @param authentication Spring Security authentication
   * @param notificationId Notification ID
   * @return Success status
   */
  @Operation(summary = "Mark a notification as read")
  @PatchMapping("mark-as-read/{notificationId}")
  public StatusResponse markNotificationAsRead(
    Authentication authentication,
    @PathVariable UUID notificationId
  ) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    notificationService.markNotificationAsRead(notificationId, userId);
    return new StatusResponse("success");
  }

  /**
   * Mark all notifications of the authenticated user as read.
   *
   * @param authentication Spring Security authentication
   * @return Success status
   */
  @Operation(summary = "Mark all notifications as read")
  @PatchMapping("mark-all-as-read")
  public StatusResponse markAllNotificationAsRead(Authentication authentication) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    notificationService.markAllNotificationAsRead(userId);
    return new StatusResponse("success");
  }

  /**
   * Soft-delete a notification owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param notificationId Notification ID
   * @return Success status
   */
  @Operation(summary = "Delete a notification")
  @DeleteMapping("{notificationId}")
  public StatusResponse deleteNotification(
    Authentication authentication,
    @PathVariable UUID notificationId
  ) {
    UUID userId = authenticatedUserService.requireUserId(authentication);
    notificationService.delete(notificationId, userId);
    return new StatusResponse("success");
  }
}
