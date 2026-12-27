package com.crm.karma.responses;

import com.crm.karma.models.Sector;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Public sector representation returned by API endpoints.
 */
@Schema(description = "Sector details")
public record SectorResponse(
  @Schema(description = "Sector ID")
  UUID id,

  @Schema(description = "Sector's name")
  String name,

  @Schema(description = "ID of user who created it")
  UUID userId,

  @Schema(description = "Active status of the sector")
  Boolean active,

  @Schema(description = "Creation date")
  Instant createdAt,

  @Schema(description = "Last update date")
  Instant updatedAt
) {

  /**
   * Maps a {@link Sector} entity to a {@link SectorResponse}, or returns {@code null} when the input is {@code null}.
   *
   * @param sector Sector entity to map
   * @return Mapped {@link SectorResponse}, or {@code null}
   */
  public static SectorResponse from(Sector sector) {
    if (sector == null) {
      return null;
    }

    return new SectorResponse(
      sector.getId(),
      sector.getName(),
      sector.getUserId(),
      sector.getActive(),
      sector.getCreatedAt(),
      sector.getUpdatedAt()
    );
  }
}

