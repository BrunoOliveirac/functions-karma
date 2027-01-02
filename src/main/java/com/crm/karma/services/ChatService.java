package com.crm.karma.services;

import com.crm.karma.enums.ChatCloseReason;
import com.crm.karma.enums.ChatMessageKind;
import com.crm.karma.enums.ChatStatus;
import com.crm.karma.enums.ChatType;
import com.crm.karma.enums.UserType;
import com.crm.karma.models.Chat;
import com.crm.karma.models.ChatMessage;
import com.crm.karma.models.ChatParticipant;
import com.crm.karma.models.Ticket;
import com.crm.karma.models.User;
import com.crm.karma.repositories.ChatMessageRepository;
import com.crm.karma.repositories.ChatParticipantRepository;
import com.crm.karma.repositories.ChatRepository;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.responses.ChatContactResponse;
import com.crm.karma.responses.ChatMessagePageResponse;
import com.crm.karma.responses.ChatMessageResponse;
import com.crm.karma.responses.ChatSummaryResponse;
import com.crm.karma.utils.HtmlSanitizer;
import com.crm.karma.utils.NormalizerChatMedia;
import com.crm.karma.ws.WebSocketSessionRegistry;
import com.crm.karma.ws.WsEnvelope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ChatService {

  private static final int MAX_PREVIEW_LENGTH = 140;
  private static final int MAX_MESSAGE_LENGTH = 4000;
  private static final int DEFAULT_PAGE_SIZE = 30;
  private static final int MAX_PAGE_SIZE = 100;

  private final ChatRepository chatRepository;
  private final ChatParticipantRepository participantRepository;
  private final ChatMessageRepository messageRepository;
  private final UserRepository userRepository;
  private final UserMemberService userMemberService;
  private final WebSocketSessionRegistry sessionRegistry;

  public ChatService(
    ChatRepository chatRepository,
    ChatParticipantRepository participantRepository,
    ChatMessageRepository messageRepository,
    UserRepository userRepository,
    UserMemberService userMemberService,
    WebSocketSessionRegistry sessionRegistry
  ) {
    this.chatRepository = chatRepository;
    this.participantRepository = participantRepository;
    this.messageRepository = messageRepository;
    this.userRepository = userRepository;
    this.userMemberService = userMemberService;
    this.sessionRegistry = sessionRegistry;
  }

  public static String buildDirectKey(UUID firstId, UUID secondId) {
    String a = firstId.toString();
    String b = secondId.toString();
    return a.compareTo(b) <= 0 ? a + ":" + b : b + ":" + a;
  }

  public List<ChatContactResponse> listContacts(User currentUser) {
    if (currentUser.getType() == UserType.USER) {
      return userMemberService.listAllLinkedMembers(currentUser.getId())
        .stream()
        .map(ChatContactResponse::from)
        .toList();
    }

    if (currentUser.getType() == UserType.MEMBER) {
      return userMemberService.listAllLinkedUsers(currentUser.getId())
        .stream()
        .map(ChatContactResponse::from)
        .toList();
    }

    return List.of();
  }

  public long getUnreadChatsCount(UUID userId) {
    return participantRepository.countByUserIdAndUnreadCountGreaterThan(userId, 0);
  }

  public List<ChatSummaryResponse> listChats(
    User currentUser,
    ChatStatus status,
    ChatType type,
    String query
  ) {
    List<Chat> chats = chatRepository.findUserChats(currentUser.getId(), status, type);
    if (chats.isEmpty()) {
      return List.of();
    }

    List<UUID> chatIds = chats.stream().map(Chat::getId).toList();
    List<ChatParticipant> allParticipants = participantRepository.findByChatIdInWithUser(chatIds);
    Map<UUID, List<ChatParticipant>> byChat = new HashMap<>();
    for (ChatParticipant participant : allParticipants) {
      byChat.computeIfAbsent(participant.getChat().getId(), k -> new ArrayList<>()).add(participant);
    }

    String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    Set<UUID> chatIdsMatchingMessages = normalizedQuery.isEmpty()
      ? Set.of()
      : new HashSet<>(messageRepository.findChatIdsMatchingText(chatIds, normalizedQuery));
    List<ChatSummaryResponse> summaries = new ArrayList<>();

    for (Chat chat : chats) {
      List<ChatParticipant> participants = byChat.getOrDefault(chat.getId(), List.of());
      ChatSummaryResponse summary = toSummary(chat, participants, currentUser);
      boolean matches = normalizedQuery.isEmpty()
        || matchesQuery(summary, normalizedQuery)
        || chatIdsMatchingMessages.contains(chat.getId());
      if (matches) {
        summaries.add(summary);
      }
    }

    return summaries;
  }

  public ChatSummaryResponse getChatByTicketId(User currentUser, UUID ticketId) {
    Chat chat = chatRepository.findByTicketIdWithDetails(ticketId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found for ticket"));

    List<ChatParticipant> participants = participantRepository.findByChatIdWithUser(chat.getId());
    boolean isMember = participants.stream().anyMatch(p -> p.getUser().getId().equals(currentUser.getId()));
    if (!isMember) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a participant of this chat");
    }

    return toSummary(chat, participants, currentUser);
  }

  @Transactional
  public ChatSummaryResponse openOrCreateDirectChat(User currentUser, UUID targetUserId) {
    if (currentUser.getId().equals(targetUserId)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot start a chat with yourself");
    }

    User targetUser = userRepository.findById(targetUserId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target user not found"));

    if (!areLinked(currentUser, targetUser)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Users are not linked");
    }

    String directKey = buildDirectKey(currentUser.getId(), targetUser.getId());
    Chat existing = chatRepository.findByDirectKey(directKey).orElse(null);
    if (existing != null) {
      List<ChatParticipant> participants = participantRepository.findByChatIdWithUser(existing.getId());
      return toSummary(existing, participants, currentUser);
    }

    Instant now = Instant.now();
    Chat chat = Chat.builder()
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .directKey(directKey)
      .lastMessageAt(now)
      .build();

    chat = chatRepository.save(chat);

    ChatParticipant p1 = ChatParticipant.builder()
      .chat(chat)
      .user(currentUser)
      .unreadCount(0)
      .lastReadAt(now)
      .build();

    ChatParticipant p2 = ChatParticipant.builder()
      .chat(chat)
      .user(targetUser)
      .unreadCount(0)
      .lastReadAt(now)
      .build();

    List<ChatParticipant> savedParticipants = participantRepository.saveAll(List.of(p1, p2));
    return toSummary(chat, savedParticipants, currentUser);
  }

  @Transactional
  public Chat createTicketChat(Ticket ticket, User support) {
    Chat existing = chatRepository.findByTicketIdWithDetails(ticket.getId()).orElse(null);
    if (existing != null) {
      return existing;
    }

    Instant now = Instant.now();
    Chat chat = Chat.builder()
      .type(ChatType.TICKET)
      .status(ChatStatus.OPEN)
      .ticket(ticket)
      .lastMessageAt(now)
      .lastMessagePreview(truncatePreview(ticket.getTitle()))
      .build();

    chat = chatRepository.save(chat);

    ChatParticipant ownerParticipant = ChatParticipant.builder()
      .chat(chat)
      .user(ticket.getUser())
      .unreadCount(1)
      .build();

    ChatParticipant supportParticipant = ChatParticipant.builder()
      .chat(chat)
      .user(support)
      .unreadCount(0)
      .lastReadAt(now)
      .build();

    List<ChatParticipant> participants = participantRepository.saveAll(
      List.of(ownerParticipant, supportParticipant)
    );

    ChatMessage systemMessage = ChatMessage.builder()
      .chat(chat)
      .sender(support)
      .kind(ChatMessageKind.SYSTEM)
      .systemCode("chat_started")
      .build();

    ChatMessage openingMessage = ChatMessage.builder()
      .chat(chat)
      .sender(ticket.getUser())
      .kind(ChatMessageKind.TICKET_OPENING)
      .text(buildTicketOpeningText(ticket))
      .build();

    List<ChatMessage> initialMessages = messageRepository.saveAll(List.of(systemMessage, openingMessage));
    List<ChatMessageResponse> initialMessageDtos = initialMessages.stream()
      .map(ChatMessageResponse::from)
      .toList();

    for (ChatParticipant participant : participants) {
      User recipient = participant.getUser();
      ChatSummaryResponse summary = toSummary(chat, participants, recipient);
      long unreadChatsCount = getUnreadChatsCount(recipient.getId());

      Map<String, Object> payload = new HashMap<>();
      payload.put("chat", summary);
      payload.put("initialMessages", initialMessageDtos);
      payload.put("unreadChatsCount", unreadChatsCount);

      sessionRegistry.sendToUser(recipient.getId(), WsEnvelope.of("chat.created", payload));
    }

    return chat;
  }

  /**
   * Sends a chat message supporting text, image, audio, or image + text, optionally replying
   * to an existing message in the same conversation.
   *
   * @param chatId           target conversation ID
   * @param senderId         authenticated sender user ID
   * @param rawText          optional text body (line breaks preserved, trimmed)
   * @param rawImage         optional base64 image data URL
   * @param rawAudio         optional base64 audio data URL
   * @param replyToMessageId optional referenced message ID in the same chat
   * @param clientMessageId  optional client-generated correlation ID
   * @return created message DTO
   */
  @Transactional
  public ChatMessageResponse sendMessage(
    UUID chatId,
    UUID senderId,
    String rawText,
    String rawImage,
    String rawAudio,
    UUID replyToMessageId,
    String clientMessageId
  ) {
    String text = sanitizeMessageText(rawText);
    String image = NormalizerChatMedia.normalizeImage(rawImage);
    String audio = NormalizerChatMedia.normalizeAudio(rawAudio);
    validateMessagePayload(text, image, audio);

    Chat chat = chatRepository.findByIdWithDetails(chatId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found"));

    if (chat.getStatus() != ChatStatus.OPEN) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Chat is closed");
    }

    List<ChatParticipant> participants = participantRepository.findByChatIdWithUser(chatId);
    ChatParticipant senderParticipant = participants.stream()
      .filter(p -> p.getUser().getId().equals(senderId))
      .findFirst()
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a participant of this chat"));

    User sender = senderParticipant.getUser();
    User otherUser = participants.stream()
      .map(ChatParticipant::getUser)
      .filter(u -> !u.getId().equals(senderId))
      .findFirst()
      .orElse(null);

    if (chat.getType() == ChatType.DIRECT && (otherUser == null || !areLinked(sender, otherUser))) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "DIRECT_CHAT_UNLINKED");
    }

    ChatMessage replyTarget = resolveReplyTarget(chatId, replyToMessageId);
    ChatMessageKind kind = resolveMessageKind(image, audio);

    Instant now = Instant.now();
    ChatMessage message = ChatMessage.builder()
      .chat(chat)
      .sender(sender)
      .replyTo(replyTarget)
      .kind(kind)
      .text(text)
      .image(image)
      .audio(audio)
      .build();

    message = messageRepository.save(message);

    chat.setLastMessageAt(now);
    chat.setLastMessagePreview(buildLastMessagePreview(text, kind));
    chatRepository.save(chat);

    for (ChatParticipant participant : participants) {
      if (participant.getUser().getId().equals(senderId)) {
        participant.setUnreadCount(0);
        participant.setLastReadAt(now);
      } else {
        int current = participant.getUnreadCount() == null ? 0 : participant.getUnreadCount();
        participant.setUnreadCount(current + 1);
      }
    }
    participantRepository.saveAll(participants);

    ChatMessageResponse messageDto = ChatMessageResponse.from(message);

    for (ChatParticipant participant : participants) {
      User recipient = participant.getUser();
      ChatSummaryResponse summary = toSummary(chat, participants, recipient);
      long unreadChatsCount = getUnreadChatsCount(recipient.getId());

      Map<String, Object> payload = new HashMap<>();
      payload.put("chatId", chat.getId());
      payload.put("message", messageDto);
      payload.put("chat", summary);
      payload.put("unreadChatsCount", unreadChatsCount);
      if (clientMessageId != null && !clientMessageId.isBlank()) {
        payload.put("clientMessageId", clientMessageId);
      }

      sessionRegistry.sendToUser(recipient.getId(), WsEnvelope.of("chat.message.created", payload));
    }

    return messageDto;
  }

  @Transactional
  public long markAsRead(UUID chatId, UUID userId) {
    ChatParticipant participant = participantRepository.findByChatIdAndUserId(chatId, userId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a participant of this chat"));

    Instant now = Instant.now();
    participant.setUnreadCount(0);
    participant.setLastReadAt(now);
    participantRepository.save(participant);

    long unreadChatsCount = getUnreadChatsCount(userId);

    Map<String, Object> payload = new HashMap<>();
    payload.put("chatId", chatId);
    payload.put("userId", userId);
    payload.put("lastReadAt", now);
    payload.put("unreadChatsCount", unreadChatsCount);

    sessionRegistry.sendToUser(userId, WsEnvelope.of("chat.read.updated", payload));
    return unreadChatsCount;
  }

  @Transactional
  public void closeTicketChat(Ticket ticket, User actor, ChatCloseReason reason) {
    Chat chat = chatRepository.findByTicketIdWithDetails(ticket.getId()).orElse(null);
    if (chat == null || chat.getStatus() == ChatStatus.CLOSED) {
      return;
    }

    Instant now = Instant.now();
    chat.setStatus(ChatStatus.CLOSED);
    chat.setClosedAt(now);
    chat.setClosedBy(actor);
    chat.setCloseReason(reason);
    chatRepository.save(chat);

    String systemCode = switch (reason) {
      case MANUAL_RESOLVED -> "chat_closed_resolved";
      case MANUAL_CANCELLED -> "chat_closed_cancelled";
      case AUTO_INACTIVITY -> "chat_closed_inactivity";
    };

    ChatMessage systemMessage = ChatMessage.builder()
      .chat(chat)
      .sender(actor)
      .kind(ChatMessageKind.SYSTEM)
      .systemCode(systemCode)
      .build();

    systemMessage = messageRepository.save(systemMessage);
    ChatMessageResponse systemMessageDto = ChatMessageResponse.from(systemMessage);

    List<ChatParticipant> participants = participantRepository.findByChatIdWithUser(chat.getId());
    for (ChatParticipant participant : participants) {
      Map<String, Object> payload = new HashMap<>();
      payload.put("chatId", chat.getId());
      payload.put("status", chat.getStatus());
      payload.put("closeReason", reason);
      payload.put("closedAt", now);
      payload.put("closedById", actor != null ? actor.getId() : null);
      payload.put("closedByName", actor != null ? actor.getName() : null);
      payload.put("systemMessage", systemMessageDto);

      sessionRegistry.sendToUser(participant.getUser().getId(), WsEnvelope.of("chat.closed", payload));
    }
  }

  public ChatMessagePageResponse listMessages(User currentUser, UUID chatId, String cursor, int pageSize) {
    participantRepository.findByChatIdAndUserId(chatId, currentUser.getId())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a participant of this chat"));

    int normalizedSize = Math.min(Math.max(pageSize <= 0 ? DEFAULT_PAGE_SIZE : pageSize, 1), MAX_PAGE_SIZE);
    PageRequest fetchLimit = PageRequest.of(0, normalizedSize + 1);

    List<ChatMessage> fetched = com.crm.karma.utils.CursorCodec.decode(cursor)
      .map(keyset -> messageRepository.findOlderByChatId(chatId, keyset.createdAt(), keyset.id(), fetchLimit))
      .orElseGet(() -> messageRepository.findLatestByChatId(chatId, fetchLimit));

    boolean hasMore = fetched.size() > normalizedSize;
    List<ChatMessage> slice = hasMore ? fetched.subList(0, normalizedSize) : fetched;

    String nextCursor = null;
    if (hasMore && !slice.isEmpty()) {
      ChatMessage oldest = slice.get(slice.size() - 1);
      nextCursor = com.crm.karma.utils.CursorCodec.encode(oldest.getCreatedAt(), oldest.getId());
    }

    List<ChatMessageResponse> items = new ArrayList<>(
      slice.stream().map(ChatMessageResponse::from).toList()
    );
    Collections.reverse(items);

    return new ChatMessagePageResponse(items, hasMore, nextCursor);
  }

  public List<Chat> findInactiveOpenTicketChats(Instant cutoff) {
    return chatRepository.findInactiveOpenTicketChats(cutoff);
  }

  private boolean areLinked(User first, User second) {
    if (first.getType() == UserType.USER && second.getType() == UserType.MEMBER) {
      return userMemberService.findByMemberIdAndUserId(second.getId(), first.getId()).isPresent();
    }

    if (first.getType() == UserType.MEMBER && second.getType() == UserType.USER) {
      return userMemberService.findByMemberIdAndUserId(first.getId(), second.getId()).isPresent();
    }

    return false;
  }

  private ChatSummaryResponse toSummary(
    Chat chat,
    List<ChatParticipant> participants,
    User viewer
  ) {
    ChatParticipant self = participants.stream()
      .filter(p -> p.getUser().getId().equals(viewer.getId()))
      .findFirst()
      .orElse(null);

    User other = participants.stream()
      .map(ChatParticipant::getUser)
      .filter(u -> !u.getId().equals(viewer.getId()))
      .findFirst()
      .orElse(null);

    Ticket ticket = chat.getTicket();
    User closedBy = chat.getClosedBy();

    boolean canSend = chat.getStatus() == ChatStatus.OPEN;
    String readOnlyReason = null;

    if (chat.getStatus() == ChatStatus.CLOSED) {
      canSend = false;
      readOnlyReason = "CLOSED";
    } else if (chat.getType() == ChatType.DIRECT && (other == null || !areLinked(viewer, other))) {
      canSend = false;
      readOnlyReason = "UNLINKED";
    }

    return new ChatSummaryResponse(
      chat.getId(),
      chat.getType(),
      chat.getStatus(),
      ticket != null ? ticket.getId() : null,
      ticket != null ? ticket.getCode() : null,
      ticket != null ? ticket.getTitle() : null,
      ticket != null ? ticket.getStatus() : null,
      other != null ? other.getId() : null,
      other != null ? other.getName() : null,
      other != null ? other.getEmail() : null,
      other != null ? other.getAvatar() : null,
      other != null ? other.getType() : null,
      self != null && self.getUnreadCount() != null ? self.getUnreadCount() : 0,
      self != null ? self.getLastReadAt() : null,
      chat.getLastMessageAt(),
      chat.getLastMessagePreview(),
      chat.getClosedAt(),
      closedBy != null ? closedBy.getId() : null,
      closedBy != null ? closedBy.getName() : null,
      chat.getCloseReason(),
      canSend,
      readOnlyReason,
      chat.getCreatedAt()
    );
  }

  private boolean matchesQuery(ChatSummaryResponse summary, String normalizedQuery) {
    if (summary.otherUserName() != null
      && summary.otherUserName().toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
      return true;
    }

    if (summary.ticketTitle() != null
      && summary.ticketTitle().toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
      return true;
    }

    if (summary.ticketCode() != null) {
      String stripped = normalizedQuery.startsWith("#") ? normalizedQuery.substring(1) : normalizedQuery;
      String code = String.valueOf(summary.ticketCode());
      String padded = String.format("%02d", summary.ticketCode());
      if (code.contains(stripped) || padded.contains(stripped)) {
        return true;
      }
    }

    return false;
  }

  private String buildTicketOpeningText(Ticket ticket) {
    String title = ticket.getTitle() == null ? "" : ticket.getTitle().trim();
    String description = ticket.getDescription() == null ? "" : ticket.getDescription().trim();

    if (title.isEmpty()) {
      return description;
    }

    if (description.isEmpty()) {
      return title;
    }

    return title + "\n\n" + description;
  }

  private String sanitizeMessageText(String rawText) {
    String sanitized = HtmlSanitizer.sanitize(rawText);
    if (sanitized == null || sanitized.isBlank()) {
      return null;
    }

    String trimmed = sanitized.trim();
    if (trimmed.length() > MAX_MESSAGE_LENGTH) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is too long");
    }

    return trimmed;
  }

  private void validateMessagePayload(String text, String image, String audio) {
    if (text == null && image == null && audio == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content is required");
    }

    if (audio != null && (image != null || text != null)) {
      throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Audio messages cannot be combined with text or image"
      );
    }
  }

  private ChatMessageKind resolveMessageKind(String image, String audio) {
    if (audio != null) {
      return ChatMessageKind.AUDIO;
    }

    if (image != null) {
      return ChatMessageKind.IMAGE;
    }

    return ChatMessageKind.TEXT;
  }

  private ChatMessage resolveReplyTarget(UUID chatId, UUID replyToMessageId) {
    if (replyToMessageId == null) {
      return null;
    }

    ChatMessage target = messageRepository.findByIdAndChatIdWithSender(replyToMessageId, chatId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reply target message not found"));

    if (target.getKind() == ChatMessageKind.SYSTEM) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot reply to a system message");
    }

    return target;
  }

  private String buildLastMessagePreview(String text, ChatMessageKind kind) {
    if (text != null && !text.isBlank()) {
      return truncatePreview(text);
    }

    return switch (kind) {
      case IMAGE -> "[image]";
      case AUDIO -> "[audio]";
      default -> null;
    };
  }

  private String truncatePreview(String value) {
    if (value == null) {
      return null;
    }
    String singleLine = value.trim().replaceAll("\\s*\\r?\\n\\s*", " ");
    if (singleLine.length() <= MAX_PREVIEW_LENGTH) {
      return singleLine;
    }
    return singleLine.substring(0, MAX_PREVIEW_LENGTH - 1) + "…";
  }
}

