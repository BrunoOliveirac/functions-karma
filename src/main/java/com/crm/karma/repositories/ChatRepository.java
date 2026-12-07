package com.crm.karma.repositories;

import com.crm.karma.enums.ChatStatus;
import com.crm.karma.enums.ChatType;
import com.crm.karma.models.Chat;
import lombok.NonNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatRepository extends JpaRepository<@NonNull Chat, @NonNull UUID> {

  @Query("""
    SELECT c FROM Chat c
    LEFT JOIN FETCH c.ticket t
    LEFT JOIN FETCH c.closedBy cb
    WHERE c.ticket.id = :ticketId
    """)
  Optional<Chat> findByTicketIdWithDetails(@Param("ticketId") UUID ticketId);

  Optional<Chat> findByDirectKey(String directKey);

  @Query("""
    SELECT c FROM Chat c
    LEFT JOIN FETCH c.ticket t
    LEFT JOIN FETCH c.closedBy cb
    WHERE c.id = :chatId
    """)
  Optional<Chat> findByIdWithDetails(@Param("chatId") UUID chatId);

  @Query("""
    SELECT c FROM Chat c
    INNER JOIN ChatParticipant cp ON cp.chat = c
    LEFT JOIN FETCH c.ticket t
    LEFT JOIN FETCH c.closedBy cb
    WHERE cp.user.id = :userId
      AND (:status IS NULL OR c.status = :status)
      AND (:type IS NULL OR c.type = :type)
    ORDER BY COALESCE(c.lastMessageAt, c.createdAt) DESC
    """)
  List<Chat> findUserChats(
    @Param("userId") UUID userId,
    @Param("status") ChatStatus status,
    @Param("type") ChatType type
  );

  @Query("""
    SELECT c FROM Chat c
    LEFT JOIN FETCH c.ticket t
    LEFT JOIN FETCH t.user u
    LEFT JOIN FETCH t.support s
    WHERE c.type = com.crm.karma.enums.ChatType.TICKET
      AND c.status = com.crm.karma.enums.ChatStatus.OPEN
      AND COALESCE(c.lastMessageAt, c.createdAt) < :cutoff
    """)
  List<Chat> findInactiveOpenTicketChats(@Param("cutoff") Instant cutoff);
}

