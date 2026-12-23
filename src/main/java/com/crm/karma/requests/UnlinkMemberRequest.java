package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

import java.util.UUID;

@Getter
public class UnlinkMemberRequest {

  @NotNull(message = "Member ID is required")
  @Schema(description = "Member ID")
  UUID memberId;
}
