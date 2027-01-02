package com.crm.karma.controllers;

import com.crm.karma.enums.ChatStatus;
import com.crm.karma.enums.ChatType;
import com.crm.karma.models.User;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.requests.OpenDirectChatRequest;
import com.crm.karma.requests.SendChatMessageRequest;
import com.crm.karma.responses.ChatContactResponse;
import com.crm.karma.responses.ChatMessagePageResponse;
import com.crm.karma.responses.ChatMessageResponse;
import com.crm.karma.responses.ChatSummaryResponse;
import com.crm.karma.responses.UnreadChatsCountResponse;
import com.crm.karma.services.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/chats")
@PreAuthorize("hasAnyRole('MEMBER', 'USER', 'SUPPORT')")
@Tag(name = "Chat")
public class ChatController {

  private final ChatService chatService;
  private final UserRepository userRepository;

  public ChatController(ChatService chatService, UserRepository userRepository) {
    this.chatService = chatService;
    this.userRepository = userRepository;
  }

  @Operation(summary = "List conversations for the authenticated user")
  @GetMapping
  public List<ChatSummaryResponse> listChats(
    Authentication authentication,
    @RequestParam(required = false) ChatStatus status,
    @RequestParam(required = false) ChatType type,
    @RequestParam(required = false, defaultValue = "") String query
  ) {
    User currentUser = requireAuthenticatedUser(authentication);
    return chatService.listChats(currentUser, status, type, query);
  }

  @Operation(summary = "Count how many unread conversations the authenticated user has")
  @GetMapping("/unread-count")
  public UnreadChatsCountResponse getUnreadCount(Authentication authentication) {
    User currentUser = requireAuthenticatedUser(authentication);
    return new UnreadChatsCountResponse(chatService.getUnreadChatsCount(currentUser.getId()));
  }

  @Operation(summary = "List linked contacts available to start a direct chat")
  @GetMapping("/contacts")
  public List<ChatContactResponse> listContacts(Authentication authentication) {
    User currentUser = requireAuthenticatedUser(authentication);
    return chatService.listContacts(currentUser);
  }

  @Operation(summary = "Open or create the permanent direct chat between a linked user and member")
  @PostMapping("/direct")
  public ChatSummaryResponse openOrCreateDirectChat(
    Authentication authentication,
    @Valid @RequestBody OpenDirectChatRequest request
  ) {
    User currentUser = requireAuthenticatedUser(authentication);
    return chatService.openOrCreateDirectChat(currentUser, request.targetUserId());
  }

  @Operation(summary = "Get the support chat associated with a specific ticket")
  @GetMapping("/by-ticket/{ticketId}")
  public ChatSummaryResponse getByTicket(
    Authentication authentication,
    @PathVariable UUID ticketId
  ) {
    User currentUser = requireAuthenticatedUser(authentication);
    return chatService.getChatByTicketId(currentUser, ticketId);
  }

  @Operation(summary = "List cursor-paginated messages of a chat")
  @GetMapping("/{chatId}/messages")
  public ChatMessagePageResponse listMessages(
    Authentication authentication,
    @PathVariable UUID chatId,
    @RequestParam(required = false) String cursor,
    @RequestParam(defaultValue = "30") int pageSize
  ) {
    User currentUser = requireAuthenticatedUser(authentication);
    return chatService.listMessages(currentUser, chatId, cursor, pageSize);
  }

  @Operation(summary = "Send a message (text, image, audio, or image + text) to a chat")
  @PostMapping("/{chatId}/messages")
  public ChatMessageResponse sendMessage(
    Authentication authentication,
    @PathVariable UUID chatId,
    @Valid @RequestBody SendChatMessageRequest request
  ) {
    User currentUser = requireAuthenticatedUser(authentication);
    return chatService.sendMessage(
      chatId,
      currentUser.getId(),
      request.text(),
      request.image(),
      request.audio(),
      request.replyToMessageId(),
      request.clientMessageId()
    );
  }

  @Operation(summary = "Mark all messages in a chat as read for the authenticated user")
  @PatchMapping("/{chatId}/read")
  public UnreadChatsCountResponse markAsRead(
    Authentication authentication,
    @PathVariable UUID chatId
  ) {
    User currentUser = requireAuthenticatedUser(authentication);
    long unreadChatsCount = chatService.markAsRead(chatId, currentUser.getId());
    return new UnreadChatsCountResponse(unreadChatsCount);
  }

  private User requireAuthenticatedUser(Authentication authentication) {
    return userRepository.findByEmail(authentication.getName())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
  }
}

