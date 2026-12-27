package com.crm.karma.requests;

import com.crm.karma.enums.TicketStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

public record ListTicketsQueryRequest(
  @Schema(description = "1-based page number")
  int page,
  @Schema(description = "Tickets per page, default is 5")
  int pageSize,
  @Schema(description = "Optional search on title, description, and ticket code")
  String query,
  @Schema(description = "Optional status filter")
  TicketStatus status,
  @Schema(description = "Optional creation date start, inclusive (yyyy-MM-dd)")
  LocalDate startDate,
  @Schema(description = "Optional creation date end, inclusive (yyyy-MM-dd)")
  LocalDate endDate,
  @Schema(description = "IANA time zone used to resolve the calendar dates. Blank means UTC")
  String timeZone
) {
}
