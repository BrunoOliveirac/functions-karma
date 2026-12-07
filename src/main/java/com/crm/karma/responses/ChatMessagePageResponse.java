package com.crm.karma.responses;

import java.util.List;

public record ChatMessagePageResponse(
  List<ChatMessageResponse> items,
  boolean hasMore,
  int page,
  int totalPages,
  long total
) {
}

