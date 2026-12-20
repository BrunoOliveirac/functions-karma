package com.crm.karma.responses;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.User;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Public user representation returned by API endpoints, excluding internal
 * authentication lock and soft-delete fields.
 */
@Schema(description = "Public user representation")
public record UserResponse(
  @Schema(description = "User ID")
  UUID id,

  @Schema(description = "User's name")
  String name,

  @Schema(description = "User's e-mail")
  String email,

  @Schema(description = "User's avatar as a data URL")
  String avatar,

  @Schema(description = "User's type")
  UserType type,

  @Schema(description = "Active status of the user")
  Boolean active,

  @Schema(description = "Creation date")
  Instant createdAt,

  @Schema(description = "Last update date")
  Instant updatedAt
) {

  /**
   * Maps a {@link User} entity to a {@link UserResponse}, or returns {@code null} when the input is {@code null}.
   *
   * @param user User entity to map
   * @return Mapped {@link UserResponse}, or {@code null}
   */
  public static UserResponse from(User user) {
    if (user == null) {
      return null;
    }

    return new UserResponse(
      user.getId(),
      user.getName(),
      user.getEmail(),
      user.getAvatar(),
      user.getType(),
      user.getActive(),
      user.getCreatedAt(),
      user.getUpdatedAt()
    );
  }
}

