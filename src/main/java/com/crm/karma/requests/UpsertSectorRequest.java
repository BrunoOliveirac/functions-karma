package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

/**
 * Request payload for creating or updating a sector.
 */
@Schema(description = "Payload for creating or updating a sector")
public record UpsertSectorRequest(
  @Schema(description = "Sector ID (null when creating a new sector)")
  UUID id,

  @Schema(description = "Sector's name")
  @NotBlank(message = "Sector name is required")
  String name,

  @Schema(description = "Active status of the sector")
  Boolean active
) {
}

