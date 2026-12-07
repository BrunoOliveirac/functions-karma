package com.crm.karma.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Payload for sending a chat message containing text, image, audio, or image + text,
 * with an optional reference to a message being replied to.
 */
public record SendChatMessageRequest(
  @Schema(description = "Optional message text content (supports line breaks)")
  @Size(max = 4000, message = "Message text must be at most 4000 characters")
  String text,

  @Schema(description = "Optional image attachment as a base64 data URL (data:image/...;base64,...)")
  String image,

  @Schema(description = "Optional audio attachment as a base64 data URL (data:audio/...;base64,...)")
  String audio,

  @Schema(description = "Optional ID of an existing message in the same chat being replied to")
  UUID replyToMessageId,

  @Schema(description = "Optional client-generated message ID for optimistic reconciliation")
  String clientMessageId
) {
}
