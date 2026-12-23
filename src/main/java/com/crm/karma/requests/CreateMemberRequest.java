package com.crm.karma.requests;

import com.crm.karma.configs.PassthroughStringDeserializer;
import com.crm.karma.validations.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.List;
import java.util.UUID;

@Getter
public class CreateMemberRequest {
  @Schema(description = "Member's name")
  private String name;

  @ValidEmail
  @Schema(description = "Member's e-mail")
  private String email;

  @JsonDeserialize(using = PassthroughStringDeserializer.class)
  @Schema(description = "Member's password (required on create)")
  private String password;

  @Schema(description = "Project IDs")
  private List<UUID> projectIds;
}
