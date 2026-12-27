package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload to rotate a refresh token and issue a new token pair")
public record RefreshRequest(
  @Schema(description = "Current opaque refresh token")
  @NotBlank(message = "Refresh token is required")
  String refreshToken
) {
}

