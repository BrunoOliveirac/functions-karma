package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

import java.util.UUID;

@Getter
public class UpsertProjectRequest {

  @Schema(description = "Project ID")
  private UUID id;

  @NotBlank(message = "Project name is required")
  @Schema(description = "Project's name")
  private String name;

  @NotNull(message = "Client ID is required")
  @Schema(description = "ID of client linked to the project")
  private UUID clientId;
}
