package com.crm.karma.requests;

import com.crm.karma.configs.PassthroughStringDeserializer;
import com.crm.karma.validations.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.UUID;

@Getter
public class UpsertSupportRequest {
  @Schema(description = "Support identifier")
  private UUID id;

  @Schema(description = "Support's name")
  private String name;

  @ValidEmail
  @Schema(description = "Support's e-mail")
  private String email;

  @JsonDeserialize(using = PassthroughStringDeserializer.class)
  @Schema(description = "Support's password (required on create)")
  private String password;

  @Schema(description = "Active status of the support")
  private Boolean active;
}
