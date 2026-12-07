package com.crm.karma.responses;

import com.crm.karma.enums.ChatCloseReason;
import com.crm.karma.enums.ChatStatus;
import com.crm.karma.enums.ChatType;
import com.crm.karma.enums.TicketStatus;
import com.crm.karma.enums.UserType;

import java.time.Instant;
import java.util.UUID;

public record ChatSummaryResponse(
  UUID id,
  ChatType type,
  ChatStatus status,
  UUID ticketId,
  Long ticketCode,
  String ticketTitle,
  TicketStatus ticketStatus,
  UUID otherUserId,
  String otherUserName,
  String otherUserEmail,
  String otherUserAvatar,
  UserType otherUserType,
  int unreadCount,
  Instant lastReadAt,
  Instant lastMessageAt,
  String lastMessagePreview,
  Instant closedAt,
  UUID closedById,
  String closedByName,
  ChatCloseReason closeReason,
  boolean canSend,
  String readOnlyReason,
  Instant createdAt
) {
}

