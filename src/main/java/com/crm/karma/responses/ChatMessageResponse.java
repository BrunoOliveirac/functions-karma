package com.crm.karma.responses;

import com.crm.karma.enums.ChatMessageKind;
import com.crm.karma.enums.UserType;
import com.crm.karma.models.ChatMessage;
import com.crm.karma.models.User;

import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO representing a single message inside a chat conversation.
 */
public record ChatMessageResponse(
  UUID id,
  UUID chatId,
  UUID senderId,
  String senderName,
  String senderAvatar,
  UserType senderType,
  ChatMessageKind kind,
  String systemCode,
  String text,
  String image,
  String audio,
  ChatMessageReplyResponse replyTo,
  Instant createdAt
) {
  /**
   * Maps a {@link ChatMessage} entity to its API response representation.
   *
   * @param message persisted chat message entity
   * @return mapped {@link ChatMessageResponse}
   */
  public static ChatMessageResponse from(ChatMessage message) {
    User sender = message.getSender();
    return new ChatMessageResponse(
      message.getId(),
      message.getChat().getId(),
      sender != null ? sender.getId() : null,
      sender != null ? sender.getName() : null,
      sender != null ? sender.getAvatar() : null,
      sender != null ? sender.getType() : null,
      message.getKind(),
      message.getSystemCode(),
      message.getText(),
      message.getImage(),
      message.getAudio(),
      ChatMessageReplyResponse.from(message.getReplyTo()),
      message.getCreatedAt()
    );
  }
}
