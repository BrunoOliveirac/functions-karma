package com.crm.karma.requests;

import com.crm.karma.configs.PassthroughStringDeserializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import tools.jackson.databind.annotation.JsonDeserialize;

@Getter
public class UpdateSupportPasswordRequest {
  @NotBlank(message = "Password is required")
  @JsonDeserialize(using = PassthroughStringDeserializer.class)
  @Schema(description = "Support's new password")
  private String password;
}
