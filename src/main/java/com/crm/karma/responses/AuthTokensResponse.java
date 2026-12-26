package com.crm.karma.responses;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Pair of short-lived access token and rotatable refresh token")
public record AuthTokensResponse(
  @Schema(description = "Short-lived JWT access token")
  String accessToken,
  @Schema(description = "Opaque rotatable refresh token")
  String refreshToken,
  @Schema(description = "Access token lifetime in seconds")
  long accessTokenExpiresIn,
  @Schema(description = "Refresh token lifetime in seconds")
  long refreshTokenExpiresIn
) {
}

