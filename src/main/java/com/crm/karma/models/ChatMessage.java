package com.crm.karma.models;

import com.crm.karma.enums.ChatMessageKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "chat_messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class ChatMessage extends Model {

  @Schema(description = "Chat conversation this message belongs to")
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "chat_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Chat chat;

  @Schema(description = "Author of the message (or actor for system events)")
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "sender_id")
  @OnDelete(action = OnDeleteAction.SET_NULL)
  private User sender;

  @Schema(description = "Message being replied to, if any")
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reply_to_message_id")
  @OnDelete(action = OnDeleteAction.SET_NULL)
  private ChatMessage replyTo;

  @Schema(description = "Kind of message")
  @Enumerated(EnumType.STRING)
  @Builder.Default
  @Column(nullable = false, length = 30)
  private ChatMessageKind kind = ChatMessageKind.TEXT;

  @Schema(description = "Localized system event code (used for system chips)")
  @Column(name = "system_code", length = 60)
  private String systemCode;

  @Schema(description = "Message text content")
  @Column(name = "text", columnDefinition = "TEXT")
  private String text;

  @Schema(description = "Optional image attachment as a base64 data URL")
  @Column(name = "image", columnDefinition = "TEXT")
  private String image;

  @Schema(description = "Optional audio attachment as a base64 data URL")
  @Column(name = "audio", columnDefinition = "TEXT")
  private String audio;
}

