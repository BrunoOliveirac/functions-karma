package com.crm.karma.services;

import com.crm.karma.enums.ChatCloseReason;
import com.crm.karma.enums.ChatMessageKind;
import com.crm.karma.enums.ChatStatus;
import com.crm.karma.enums.ChatType;
import com.crm.karma.enums.TicketStatus;
import com.crm.karma.enums.UserType;
import com.crm.karma.models.Chat;
import com.crm.karma.models.ChatMessage;
import com.crm.karma.models.ChatParticipant;
import com.crm.karma.models.Ticket;
import com.crm.karma.models.User;
import com.crm.karma.models.UserMember;
import com.crm.karma.repositories.ChatMessageRepository;
import com.crm.karma.repositories.ChatParticipantRepository;
import com.crm.karma.repositories.ChatRepository;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.responses.ChatSummaryResponse;
import com.crm.karma.ws.WebSocketSessionRegistry;
import com.crm.karma.ws.WsEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

  @Mock
  private ChatRepository chatRepository;
  @Mock
  private ChatParticipantRepository participantRepository;
  @Mock
  private ChatMessageRepository messageRepository;
  @Mock
  private UserRepository userRepository;
  @Mock
  private UserMemberService userMemberService;
  @Mock
  private WebSocketSessionRegistry sessionRegistry;

  private ChatService chatService;

  @BeforeEach
  void setUp() {
    chatService = new ChatService(
      chatRepository,
      participantRepository,
      messageRepository,
      userRepository,
      userMemberService,
      sessionRegistry
    );
  }

  @Test
  void buildDirectKeyIsDeterministicRegardlessOfOrder() {
    UUID first = UUID.randomUUID();
    UUID second = UUID.randomUUID();
    assertEquals(ChatService.buildDirectKey(first, second), ChatService.buildDirectKey(second, first));
  }

  @Test
  void createTicketChatCreatesSystemAndOpeningMessagesAndMarksOwnerUnread() {
    User owner = buildUser(UserType.USER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = Ticket.builder()
      .id(UUID.randomUUID())
      .code(12L)
      .title("Login failure")
      .description("Cannot sign in after reset")
      .status(TicketStatus.IN_PROGRESS)
      .user(owner)
      .support(support)
      .build();

    when(chatRepository.findByTicketIdWithDetails(ticket.getId())).thenReturn(Optional.empty());
    when(chatRepository.save(any(Chat.class))).thenAnswer(inv -> {
      Chat c = inv.getArgument(0);
      c.setId(UUID.randomUUID());
      return c;
    });
    when(participantRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
    when(messageRepository.saveAll(any())).thenAnswer(inv -> {
      List<ChatMessage> msgs = inv.getArgument(0);
      msgs.forEach(m -> m.setId(UUID.randomUUID()));
      return msgs;
    });
    when(participantRepository.countByUserIdAndUnreadCountGreaterThan(owner.getId(), 0)).thenReturn(1L);
    when(participantRepository.countByUserIdAndUnreadCountGreaterThan(support.getId(), 0)).thenReturn(0L);

    Chat created = chatService.createTicketChat(ticket, support);

    assertEquals(ChatType.TICKET, created.getType());
    assertEquals(ChatStatus.OPEN, created.getStatus());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<ChatParticipant>> participantsCaptor = ArgumentCaptor.forClass(List.class);
    verify(participantRepository).saveAll(participantsCaptor.capture());
    List<ChatParticipant> savedParticipants = participantsCaptor.getValue();
    ChatParticipant ownerParticipant = savedParticipants.stream()
      .filter(p -> p.getUser().getId().equals(owner.getId()))
      .findFirst().orElseThrow();
    ChatParticipant supportParticipant = savedParticipants.stream()
      .filter(p -> p.getUser().getId().equals(support.getId()))
      .findFirst().orElseThrow();

    assertEquals(1, ownerParticipant.getUnreadCount());
    assertEquals(0, supportParticipant.getUnreadCount());

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<ChatMessage>> messagesCaptor = ArgumentCaptor.forClass(List.class);
    verify(messageRepository).saveAll(messagesCaptor.capture());
    List<ChatMessage> savedMessages = messagesCaptor.getValue();
    assertEquals(2, savedMessages.size());
    assertEquals(ChatMessageKind.SYSTEM, savedMessages.get(0).getKind());
    assertEquals("chat_started", savedMessages.get(0).getSystemCode());
    assertNull(savedMessages.get(0).getText());
    assertEquals(ChatMessageKind.TICKET_OPENING, savedMessages.get(1).getKind());
    assertEquals("Login failure\n\nCannot sign in after reset", savedMessages.get(1).getText());

    verify(sessionRegistry).sendToUser(eq(owner.getId()), any(WsEnvelope.class));
    verify(sessionRegistry).sendToUser(eq(support.getId()), any(WsEnvelope.class));
  }

  @Test
  void sendMessageIncrementsRecipientUnreadCountAndBroadcasts() {
    User user = buildUser(UserType.USER, "Alice");
    User member = buildUser(UserType.MEMBER, "Charlie");
    Chat chat = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .directKey(ChatService.buildDirectKey(user.getId(), member.getId()))
      .build();

    ChatParticipant pUser = ChatParticipant.builder().chat(chat).user(user).unreadCount(0).build();
    ChatParticipant pMember = ChatParticipant.builder().chat(chat).user(member).unreadCount(0).build();

    when(chatRepository.findByIdWithDetails(chat.getId())).thenReturn(Optional.of(chat));
    when(participantRepository.findByChatIdWithUser(chat.getId())).thenReturn(List.of(pUser, pMember));
    when(userMemberService.findByMemberIdAndUserId(member.getId(), user.getId()))
      .thenReturn(Optional.of(UserMember.builder().user(user).member(member).build()));
    when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
      ChatMessage msg = inv.getArgument(0);
      msg.setId(UUID.randomUUID());
      return msg;
    });
    when(participantRepository.countByUserIdAndUnreadCountGreaterThan(user.getId(), 0)).thenReturn(1L);
    when(participantRepository.countByUserIdAndUnreadCountGreaterThan(member.getId(), 0)).thenReturn(0L);

    var response = chatService.sendMessage(
      chat.getId(),
      member.getId(),
      "  Hello <b>Alice</b>!\n\nLine 2  ",
      null,
      null,
      null,
      "tmp-1"
    );

    assertEquals("Hello Alice!\n\nLine 2", response.text());
    assertEquals(ChatMessageKind.TEXT, response.kind());
    assertEquals(1, pUser.getUnreadCount());
    assertEquals(0, pMember.getUnreadCount());
    verify(sessionRegistry).sendToUser(eq(user.getId()), any(WsEnvelope.class));
    verify(sessionRegistry).sendToUser(eq(member.getId()), any(WsEnvelope.class));
  }

  @Test
  void sendMessageSupportsImageWithTextAndAudioOnlyAndRejectsInvalidCombinations() {
    User user = buildUser(UserType.USER, "Alice");
    User member = buildUser(UserType.MEMBER, "Charlie");
    Chat chat = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .directKey(ChatService.buildDirectKey(user.getId(), member.getId()))
      .build();

    ChatParticipant pUser = ChatParticipant.builder().chat(chat).user(user).unreadCount(0).build();
    ChatParticipant pMember = ChatParticipant.builder().chat(chat).user(member).unreadCount(0).build();
    String sampleImage = "data:image/png;base64,iVBORw0KGgo=";
    String sampleAudio = "data:audio/webm;base64,GkXfo59ChoEB";

    when(chatRepository.findByIdWithDetails(chat.getId())).thenReturn(Optional.of(chat));
    when(participantRepository.findByChatIdWithUser(chat.getId())).thenReturn(List.of(pUser, pMember));
    when(userMemberService.findByMemberIdAndUserId(member.getId(), user.getId()))
      .thenReturn(Optional.of(UserMember.builder().user(user).member(member).build()));
    when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
      ChatMessage msg = inv.getArgument(0);
      msg.setId(UUID.randomUUID());
      return msg;
    });
    when(participantRepository.countByUserIdAndUnreadCountGreaterThan(any(), eq(0))).thenReturn(1L);

    var imageWithText = chatService.sendMessage(
      chat.getId(),
      member.getId(),
      "  Caption\nline 2  ",
      sampleImage,
      null,
      null,
      null
    );
    assertEquals(ChatMessageKind.IMAGE, imageWithText.kind());
    assertEquals("Caption\nline 2", imageWithText.text());
    assertEquals(sampleImage, imageWithText.image());
    assertNull(imageWithText.audio());

    var audioOnly = chatService.sendMessage(
      chat.getId(),
      member.getId(),
      null,
      null,
      sampleAudio,
      null,
      null
    );
    assertEquals(ChatMessageKind.AUDIO, audioOnly.kind());
    assertNull(audioOnly.text());
    assertNull(audioOnly.image());
    assertEquals(sampleAudio, audioOnly.audio());

    ResponseStatusException audioWithText = assertThrows(
      ResponseStatusException.class,
      () -> chatService.sendMessage(chat.getId(), member.getId(), "hello", null, sampleAudio, null, null)
    );
    assertEquals(HttpStatus.BAD_REQUEST, audioWithText.getStatusCode());

    ResponseStatusException audioWithImage = assertThrows(
      ResponseStatusException.class,
      () -> chatService.sendMessage(chat.getId(), member.getId(), null, sampleImage, sampleAudio, null, null)
    );
    assertEquals(HttpStatus.BAD_REQUEST, audioWithImage.getStatusCode());
  }

  @Test
  void sendMessageAttachesReplyTargetAndRejectsSystemMessageReply() {
    User user = buildUser(UserType.USER, "Alice");
    User member = buildUser(UserType.MEMBER, "Charlie");
    Chat chat = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .directKey(ChatService.buildDirectKey(user.getId(), member.getId()))
      .build();

    ChatParticipant pUser = ChatParticipant.builder().chat(chat).user(user).unreadCount(0).build();
    ChatParticipant pMember = ChatParticipant.builder().chat(chat).user(member).unreadCount(0).build();
    UUID targetId = UUID.randomUUID();
    ChatMessage targetMessage = ChatMessage.builder()
      .id(targetId)
      .chat(chat)
      .sender(user)
      .kind(ChatMessageKind.TEXT)
      .text("Original question")
      .build();

    when(chatRepository.findByIdWithDetails(chat.getId())).thenReturn(Optional.of(chat));
    when(participantRepository.findByChatIdWithUser(chat.getId())).thenReturn(List.of(pUser, pMember));
    when(userMemberService.findByMemberIdAndUserId(member.getId(), user.getId()))
      .thenReturn(Optional.of(UserMember.builder().user(user).member(member).build()));
    when(messageRepository.findByIdAndChatIdWithSender(targetId, chat.getId()))
      .thenReturn(Optional.of(targetMessage));
    when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
      ChatMessage msg = inv.getArgument(0);
      msg.setId(UUID.randomUUID());
      return msg;
    });
    when(participantRepository.countByUserIdAndUnreadCountGreaterThan(any(), eq(0))).thenReturn(1L);

    var reply = chatService.sendMessage(chat.getId(), member.getId(), "Sure!", null, null, targetId, null);

    assertNotNull(reply.replyTo());
    assertEquals(targetId, reply.replyTo().id());
    assertEquals("Alice", reply.replyTo().senderName());
    assertEquals("Original question", reply.replyTo().text());

    UUID systemMsgId = UUID.randomUUID();
    ChatMessage systemMsg = ChatMessage.builder()
      .id(systemMsgId)
      .chat(chat)
      .kind(ChatMessageKind.SYSTEM)
      .systemCode("chat_started")
      .build();
    when(messageRepository.findByIdAndChatIdWithSender(systemMsgId, chat.getId()))
      .thenReturn(Optional.of(systemMsg));

    ResponseStatusException ex = assertThrows(
      ResponseStatusException.class,
      () -> chatService.sendMessage(chat.getId(), member.getId(), "Reply", null, null, systemMsgId, null)
    );
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
  }

  @Test
  void listChatsMatchesByMessageTextAsWellAsUserName() {
    User alice = buildUser(UserType.USER, "Alice");
    User bob = buildUser(UserType.MEMBER, "Bob");
    User carol = buildUser(UserType.MEMBER, "Carol");
    Chat chatWithBob = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .build();
    Chat chatWithCarol = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .build();

    ChatParticipant p1 = ChatParticipant.builder().chat(chatWithBob).user(alice).unreadCount(0).build();
    ChatParticipant p2 = ChatParticipant.builder().chat(chatWithBob).user(bob).unreadCount(0).build();
    ChatParticipant p3 = ChatParticipant.builder().chat(chatWithCarol).user(alice).unreadCount(0).build();
    ChatParticipant p4 = ChatParticipant.builder().chat(chatWithCarol).user(carol).unreadCount(0).build();

    when(chatRepository.findUserChats(alice.getId(), ChatStatus.OPEN, null))
      .thenReturn(List.of(chatWithBob, chatWithCarol));
    when(participantRepository.findByChatIdInWithUser(List.of(chatWithBob.getId(), chatWithCarol.getId())))
      .thenReturn(List.of(p1, p2, p3, p4));
    when(messageRepository.findChatIdsMatchingText(List.of(chatWithBob.getId(), chatWithCarol.getId()), "invoice"))
      .thenReturn(List.of(chatWithCarol.getId()));
    when(userMemberService.findByMemberIdAndUserId(any(), eq(alice.getId())))
      .thenReturn(Optional.of(UserMember.builder().user(alice).member(bob).build()));

    List<ChatSummaryResponse> results = chatService.listChats(alice, ChatStatus.OPEN, null, "invoice");

    assertEquals(1, results.size());
    assertEquals(chatWithCarol.getId(), results.get(0).id());
  }

  @Test
  void sendMessageFailsWhenDirectUsersAreUnlinked() {
    User user = buildUser(UserType.USER, "Alice");
    User member = buildUser(UserType.MEMBER, "Charlie");
    Chat chat = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .build();

    ChatParticipant pUser = ChatParticipant.builder().chat(chat).user(user).unreadCount(0).build();
    ChatParticipant pMember = ChatParticipant.builder().chat(chat).user(member).unreadCount(0).build();

    when(chatRepository.findByIdWithDetails(chat.getId())).thenReturn(Optional.of(chat));
    when(participantRepository.findByChatIdWithUser(chat.getId())).thenReturn(List.of(pUser, pMember));
    when(userMemberService.findByMemberIdAndUserId(member.getId(), user.getId())).thenReturn(Optional.empty());

    ResponseStatusException ex = assertThrows(
      ResponseStatusException.class,
      () -> chatService.sendMessage(chat.getId(), member.getId(), "Still there?", null, null, null, null)
    );

    assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    assertEquals("DIRECT_CHAT_UNLINKED", ex.getReason());
  }

  @Test
  void openOrCreateDirectChatReusesExistingConversation() {
    User user = buildUser(UserType.USER, "Alice");
    User member = buildUser(UserType.MEMBER, "Charlie");
    String key = ChatService.buildDirectKey(user.getId(), member.getId());
    Chat existing = Chat.builder()
      .id(UUID.randomUUID())
      .type(ChatType.DIRECT)
      .status(ChatStatus.OPEN)
      .directKey(key)
      .build();

    ChatParticipant pUser = ChatParticipant.builder().chat(existing).user(user).unreadCount(0).build();
    ChatParticipant pMember = ChatParticipant.builder().chat(existing).user(member).unreadCount(0).build();

    when(userRepository.findById(member.getId())).thenReturn(Optional.of(member));
    when(userMemberService.findByMemberIdAndUserId(member.getId(), user.getId()))
      .thenReturn(Optional.of(UserMember.builder().user(user).member(member).build()));
    when(chatRepository.findByDirectKey(key)).thenReturn(Optional.of(existing));
    when(participantRepository.findByChatIdWithUser(existing.getId())).thenReturn(List.of(pUser, pMember));

    ChatSummaryResponse summary = chatService.openOrCreateDirectChat(user, member.getId());

    assertEquals(existing.getId(), summary.id());
    assertTrue(summary.canSend());
    verify(chatRepository, never()).save(any());
  }

  @Test
  void closeTicketChatMarksClosedAndSendsSystemMessage() {
    User owner = buildUser(UserType.USER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob");
    Ticket ticket = Ticket.builder().id(UUID.randomUUID()).user(owner).support(support).build();
    Chat chat = Chat.builder().id(UUID.randomUUID()).type(ChatType.TICKET).status(ChatStatus.OPEN).ticket(ticket).build();
    ChatParticipant p1 = ChatParticipant.builder().chat(chat).user(owner).unreadCount(0).build();
    ChatParticipant p2 = ChatParticipant.builder().chat(chat).user(support).unreadCount(0).build();

    when(chatRepository.findByTicketIdWithDetails(ticket.getId())).thenReturn(Optional.of(chat));
    when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
      ChatMessage msg = inv.getArgument(0);
      msg.setId(UUID.randomUUID());
      return msg;
    });
    when(participantRepository.findByChatIdWithUser(chat.getId())).thenReturn(List.of(p1, p2));

    chatService.closeTicketChat(ticket, owner, ChatCloseReason.MANUAL_RESOLVED);

    assertEquals(ChatStatus.CLOSED, chat.getStatus());
    assertEquals(ChatCloseReason.MANUAL_RESOLVED, chat.getCloseReason());
    assertEquals(owner, chat.getClosedBy());
    verify(sessionRegistry).sendToUser(eq(owner.getId()), any(WsEnvelope.class));
    verify(sessionRegistry).sendToUser(eq(support.getId()), any(WsEnvelope.class));
  }

  private User buildUser(UserType type, String name) {
    return User.builder()
      .id(UUID.randomUUID())
      .name(name)
      .email(name.toLowerCase().replace(" ", ".") + "@karma.com")
      .type(type)
      .build();
  }
}

