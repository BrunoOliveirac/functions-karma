package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

public record PaginatedQueryRequest(
  @Schema(description = "1-based page number")
  Integer page,
  @Schema(description = "Items per page, default is 10")
  Integer pageSize,
  @Schema(description = "Search term")
  String query
) {

  public static final int DEFAULT_PAGE_SIZE = 10;
  public static final int MAX_PAGE_SIZE = 100;

  public PaginatedQueryRequest(int page, String query) {
    this(page, DEFAULT_PAGE_SIZE, query);
  }

  public Pageable toPageable() {
    return toPageable(page, pageSize);
  }

  public String normalizedQuery() {
    return normalizeQuery(query);
  }

  public static Pageable toPageable(Integer page, Integer pageSize) {
    int safePage = page == null || page < 1 ? 1 : page;
    int rawSize = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
    int safeSize = Math.min(rawSize, MAX_PAGE_SIZE);
    return PageRequest.of(safePage - 1, safeSize);
  }

  public static String normalizeQuery(String query) {
    return query == null ? "" : query.trim();
  }
}
