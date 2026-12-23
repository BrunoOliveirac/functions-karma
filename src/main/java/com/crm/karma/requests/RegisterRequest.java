package com.crm.karma.requests;

import com.crm.karma.configs.PassthroughStringDeserializer;
import com.crm.karma.validations.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import tools.jackson.databind.annotation.JsonDeserialize;

@Getter
public class RegisterRequest {
  @Schema(description = "User's name")
  private String name;

  @ValidEmail
  @Schema(description = "User's e-mail")
  private String email;

  @JsonDeserialize(using = PassthroughStringDeserializer.class)
  @Schema(description = "User's password")
  private String password;
}
