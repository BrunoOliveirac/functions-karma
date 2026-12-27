package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AcceptTicketRequest(
  @NotNull(message = "Ticket ID is required")
  @Schema(description = "Ticket identifier")
  UUID ticketId
) {
}
