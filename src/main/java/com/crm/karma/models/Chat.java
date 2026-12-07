package com.crm.karma.models;

import com.crm.karma.enums.ChatCloseReason;
import com.crm.karma.enums.ChatStatus;
import com.crm.karma.enums.ChatType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

@Entity
@Table(name = "chats")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Chat extends Model {

  @Schema(description = "Type of chat conversation")
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ChatType type;

  @Schema(description = "Current status of the chat")
  @Enumerated(EnumType.STRING)
  @Builder.Default
  @Column(nullable = false, length = 30)
  private ChatStatus status = ChatStatus.OPEN;

  @Schema(description = "Ticket associated with a support chat")
  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "ticket_id", unique = true)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Ticket ticket;

  @Schema(description = "Canonical key identifying a unique direct chat pair")
  @Column(name = "direct_key", unique = true, length = 100)
  private String directKey;

  @Schema(description = "Timestamp of the latest message in the chat")
  @Column(name = "last_message_at")
  private Instant lastMessageAt;

  @Schema(description = "Short preview of the latest message")
  @Column(name = "last_message_preview", columnDefinition = "TEXT")
  private String lastMessagePreview;

  @Schema(description = "Timestamp when the chat was closed")
  @Column(name = "closed_at")
  private Instant closedAt;

  @Schema(description = "User who closed the chat, if closed manually")
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "closed_by_id")
  @OnDelete(action = OnDeleteAction.SET_NULL)
  private User closedBy;

  @Schema(description = "Reason the chat was closed")
  @Enumerated(EnumType.STRING)
  @Column(name = "close_reason", length = 30)
  private ChatCloseReason closeReason;
}

