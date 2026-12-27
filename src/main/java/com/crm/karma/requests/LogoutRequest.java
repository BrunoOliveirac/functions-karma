package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Optional logout payload containing the refresh token to revoke")
public record LogoutRequest(
  @Schema(description = "Opaque refresh token whose session family should be revoked")
  String refreshToken
) {
}

