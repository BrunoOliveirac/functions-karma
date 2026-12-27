package com.crm.karma.responses;

import com.crm.karma.models.Client;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Public client representation returned by API endpoints, including its optional {@link SectorResponse}.
 */
@Schema(description = "Client details")
public record ClientResponse(
  @Schema(description = "Client ID")
  UUID id,

  @Schema(description = "Client's name")
  String name,

  @Schema(description = "Client's e-mail address")
  String email,

  @Schema(description = "Client's phone")
  String phone,

  @Schema(description = "Client's cover image")
  String cover,

  @Schema(description = "Client's avatar image")
  String avatar,

  @Schema(description = "Notes about the client")
  String notes,

  @Schema(description = "ID of user who created it")
  UUID userId,

  @Schema(description = "Client's budget in cents")
  Long budget,

  @Schema(description = "Favorite customer indicator")
  Boolean favorite,

  @Schema(description = "Sector linked to the client")
  SectorResponse sector,

  @Schema(description = "Active status of the client")
  Boolean active,

  @Schema(description = "Creation date")
  Instant createdAt,

  @Schema(description = "Last update date")
  Instant updatedAt
) {

  /**
   * Maps a {@link Client} entity to a {@link ClientResponse}, or returns {@code null} when the input is {@code null}.
   *
   * @param client Client entity to map
   * @return Mapped {@link ClientResponse}, or {@code null}
   */
  public static ClientResponse from(Client client) {
    if (client == null) {
      return null;
    }

    return new ClientResponse(
      client.getId(),
      client.getName(),
      client.getEmail(),
      client.getPhone(),
      client.getCover(),
      client.getAvatar(),
      client.getNotes(),
      client.getUserId(),
      client.getBudget(),
      client.getFavorite(),
      SectorResponse.from(client.getSector()),
      client.getActive(),
      client.getCreatedAt(),
      client.getUpdatedAt()
    );
  }
}

