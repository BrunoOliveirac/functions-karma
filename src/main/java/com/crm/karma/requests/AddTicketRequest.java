package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AddTicketRequest(
  @NotBlank(message = "Title is required")
  @Schema(description = "Ticket's title")
  String title,
  @NotBlank(message = "Description is required")
  @Schema(description = "Ticket's description")
  String description
) {
}
