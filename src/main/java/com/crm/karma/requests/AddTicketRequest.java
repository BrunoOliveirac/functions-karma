package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;

public record AddTicketRequest(
  @Schema(description = "Ticket's title")
  String title,
  @Schema(description = "Ticket's description")
  String description
) {
}
