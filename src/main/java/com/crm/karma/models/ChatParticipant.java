package com.crm.karma.models;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

@Entity
@Table(
  name = "chat_participants",
  uniqueConstraints = @UniqueConstraint(name = "uq_chat_participant", columnNames = {"chat_id", "user_id"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class ChatParticipant extends Model {

  @Schema(description = "Chat conversation")
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "chat_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Chat chat;

  @Schema(description = "Participating user")
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private User user;

  @Schema(description = "Number of unread messages for this participant")
  @Builder.Default
  @Column(name = "unread_count", nullable = false)
  private Integer unreadCount = 0;

  @Schema(description = "Timestamp when this participant last read the chat")
  @Column(name = "last_read_at")
  private Instant lastReadAt;
}

