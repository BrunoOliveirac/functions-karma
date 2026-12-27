package com.crm.karma.requests;

import com.crm.karma.validations.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

@Getter
public class CheckEmailRequest {

  @ValidEmail
  @Schema(description = "Client's e-mail")
  private String email;
}
