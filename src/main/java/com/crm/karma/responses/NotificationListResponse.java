package com.crm.karma.responses;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Cursor-paginated notifications of a user")
public record NotificationListResponse(
  @Schema(description = "Notifications for the requested slice")
  List<NotificationResponse> notifications,

  @Schema(description = "Whether another slice is available")
  boolean hasMore,

  @Schema(description = "Opaque cursor to fetch the next older slice, or null when exhausted")
  String nextCursor,

  @Schema(description = "Tab counts for the current search")
  NotificationCounts counts
) {
}
