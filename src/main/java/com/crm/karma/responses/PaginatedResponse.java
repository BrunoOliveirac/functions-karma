package com.crm.karma.responses;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

@Setter
@Getter
public class PaginatedResponse<T> {

  @Schema(description = "Paginated items")
  private List<T> items;

  @Schema(description = "Total pages to be shown")
  private int totalPages;

  @Schema(description = "Total items matching the current filters")
  private long total;

  public PaginatedResponse(List<T> items, int totalPages) {
    this(items, totalPages, items != null ? items.size() : 0);
  }

  public PaginatedResponse(List<T> items, int totalPages, long total) {
    this.items = items;
    this.totalPages = totalPages;
    this.total = total;
  }

  public static <E, T> PaginatedResponse<T> from(Page<E> page, Function<E, T> mapper) {
    List<T> content = page.getContent().stream().map(mapper).toList();
    return new PaginatedResponse<>(content, page.getTotalPages(), page.getTotalElements());
  }
}
