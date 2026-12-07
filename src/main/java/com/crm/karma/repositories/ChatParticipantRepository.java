package com.crm.karma.repositories;

import com.crm.karma.models.ChatParticipant;
import lombok.NonNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatParticipantRepository extends JpaRepository<@NonNull ChatParticipant, @NonNull UUID> {

  @Query("""
    SELECT cp FROM ChatParticipant cp
    JOIN FETCH cp.user u
    WHERE cp.chat.id = :chatId
    """)
  List<ChatParticipant> findByChatIdWithUser(@Param("chatId") UUID chatId);

  @Query("""
    SELECT cp FROM ChatParticipant cp
    JOIN FETCH cp.user u
    WHERE cp.chat.id IN :chatIds
    """)
  List<ChatParticipant> findByChatIdInWithUser(@Param("chatIds") Collection<UUID> chatIds);

  Optional<ChatParticipant> findByChatIdAndUserId(UUID chatId, UUID userId);

  long countByUserIdAndUnreadCountGreaterThan(UUID userId, int threshold);
}

