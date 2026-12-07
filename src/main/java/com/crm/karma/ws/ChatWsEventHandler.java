package com.crm.karma.ws;

import com.crm.karma.services.ChatService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

@Component
public class ChatWsEventHandler implements WsEventHandler {

  public static final String EVENT_MESSAGE_SEND = "chat.message.send";
  public static final String EVENT_CHAT_READ = "chat.read";

  private final ChatService chatService;

  public ChatWsEventHandler(ChatService chatService) {
    this.chatService = chatService;
  }

  @Override
  public boolean supports(String type) {
    return EVENT_MESSAGE_SEND.equals(type) || EVENT_CHAT_READ.equals(type);
  }

  @Override
  public void handle(WebSocketSession session, UUID userId, WsEnvelope<JsonNode> envelope) {
    JsonNode payload = envelope.payload();
    if (payload == null || !payload.isObject()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payload must be a JSON object");
    }

    UUID chatId = parseUuid(payload.path("chatId").asText(""), "chatId");

    if (EVENT_MESSAGE_SEND.equals(envelope.type())) {
      String text = readOptionalText(payload, "text");
      String image = readOptionalText(payload, "image");
      String audio = readOptionalText(payload, "audio");
      UUID replyToMessageId = parseOptionalUuid(payload, "replyToMessageId");
      String clientMessageId = readOptionalText(payload, "clientMessageId");

      chatService.sendMessage(chatId, userId, text, image, audio, replyToMessageId, clientMessageId);
      return;
    }

    if (EVENT_CHAT_READ.equals(envelope.type())) {
      chatService.markAsRead(chatId, userId);
    }
  }

  private String readOptionalText(JsonNode payload, String field) {
    return payload.hasNonNull(field) ? payload.get(field).asText() : null;
  }

  private UUID parseOptionalUuid(JsonNode payload, String field) {
    if (!payload.hasNonNull(field)) {
      return null;
    }

    String raw = payload.get(field).asText("");
    if (raw.isBlank()) {
      return null;
    }

    return parseUuid(raw, field);
  }

  private UUID parseUuid(String raw, String field) {
    if (raw == null || raw.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required");
    }
    try {
      return UUID.fromString(raw);
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid UUID for " + field);
    }
  }
}

