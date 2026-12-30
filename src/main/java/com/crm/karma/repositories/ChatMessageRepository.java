package com.crm.karma.repositories;

import com.crm.karma.models.ChatMessage;
import lombok.NonNull;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<@NonNull ChatMessage, @NonNull UUID> {

  @Query("""
    SELECT m FROM ChatMessage m
    LEFT JOIN FETCH m.sender s
    LEFT JOIN FETCH m.replyTo rt
    LEFT JOIN FETCH rt.sender rts
    WHERE m.chat.id = :chatId
    ORDER BY m.createdAt DESC, m.id DESC
    """)
  List<ChatMessage> findLatestByChatId(
    @Param("chatId") UUID chatId,
    Pageable pageable
  );

  @Query("""
    SELECT m FROM ChatMessage m
    LEFT JOIN FETCH m.sender s
    LEFT JOIN FETCH m.replyTo rt
    LEFT JOIN FETCH rt.sender rts
    WHERE m.chat.id = :chatId
      AND (
        m.createdAt < :beforeCreatedAt
        OR (m.createdAt = :beforeCreatedAt AND m.id < :beforeId)
      )
    ORDER BY m.createdAt DESC, m.id DESC
    """)
  List<ChatMessage> findOlderByChatId(
    @Param("chatId") UUID chatId,
    @Param("beforeCreatedAt") Instant beforeCreatedAt,
    @Param("beforeId") UUID beforeId,
    Pageable pageable
  );

  @Query("""
    SELECT m FROM ChatMessage m
    LEFT JOIN FETCH m.sender s
    WHERE m.id = :id
      AND m.chat.id = :chatId
    """)
  Optional<ChatMessage> findByIdAndChatIdWithSender(
    @Param("id") UUID id,
    @Param("chatId") UUID chatId
  );

  @Query("""
    SELECT DISTINCT m.chat.id FROM ChatMessage m
    WHERE m.chat.id IN :chatIds
      AND m.text IS NOT NULL
      AND LOWER(m.text) LIKE LOWER(CONCAT('%', :query, '%'))
    """)
  List<UUID> findChatIdsMatchingText(
    @Param("chatIds") List<UUID> chatIds,
    @Param("query") String query
  );
}
