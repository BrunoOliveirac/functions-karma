package com.crm.karma.responses;

import com.crm.karma.models.Project;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Public project representation returned by API endpoints, including its linked {@link ClientResponse}.
 */
@Schema(description = "Project details")
public record ProjectResponse(
  @Schema(description = "Project ID")
  UUID id,

  @Schema(description = "Project's name")
  String name,

  @Schema(description = "ID of user who created it")
  UUID userId,

  @Schema(description = "Client linked to the project")
  ClientResponse client,

  @Schema(description = "Active status of the project")
  Boolean active,

  @Schema(description = "Creation date")
  Instant createdAt,

  @Schema(description = "Last update date")
  Instant updatedAt
) {

  /**
   * Maps a {@link Project} entity to a {@link ProjectResponse}, or returns {@code null} when the input is {@code null}.
   *
   * @param project Project entity to map
   * @return Mapped {@link ProjectResponse}, or {@code null}
   */
  public static ProjectResponse from(Project project) {
    if (project == null) {
      return null;
    }

    return new ProjectResponse(
      project.getId(),
      project.getName(),
      project.getUserId(),
      ClientResponse.from(project.getClient()),
      project.getActive(),
      project.getCreatedAt(),
      project.getUpdatedAt()
    );
  }
}

