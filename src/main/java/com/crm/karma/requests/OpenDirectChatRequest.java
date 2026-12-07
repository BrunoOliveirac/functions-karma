package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record OpenDirectChatRequest(
  @Schema(description = "ID of the linked member or user to chat with")
  @NotNull(message = "Target user ID is required")
  UUID targetUserId
) {
}

