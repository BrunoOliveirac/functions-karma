package com.crm.karma.responses;

import com.crm.karma.enums.ChatMessageKind;
import com.crm.karma.models.ChatMessage;
import com.crm.karma.models.User;

import java.util.UUID;

/**
 * Compact preview of a message being replied to, avoiding duplicating large base64 payloads.
 */
public record ChatMessageReplyResponse(
  UUID id,
  UUID senderId,
  String senderName,
  ChatMessageKind kind,
  String text,
  boolean hasImage,
  boolean hasAudio
) {
  /**
   * Maps a referenced {@link ChatMessage} to its reply preview DTO.
   *
   * @param message referenced message, or null
   * @return reply preview DTO, or null if {@code message} is null
   */
  public static ChatMessageReplyResponse from(ChatMessage message) {
    if (message == null) {
      return null;
    }

    User sender = message.getSender();
    return new ChatMessageReplyResponse(
      message.getId(),
      sender != null ? sender.getId() : null,
      sender != null ? sender.getName() : null,
      message.getKind(),
      message.getText(),
      message.getImage() != null && !message.getImage().isBlank(),
      message.getAudio() != null && !message.getAudio().isBlank()
    );
  }
}

