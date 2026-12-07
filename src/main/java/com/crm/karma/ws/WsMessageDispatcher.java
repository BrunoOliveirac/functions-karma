package com.crm.karma.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class WsMessageDispatcher {

  private static final Logger log = LoggerFactory.getLogger(WsMessageDispatcher.class);

  private final List<WsEventHandler> handlers;
  private final WebSocketSessionRegistry sessionRegistry;
  private final ObjectMapper objectMapper;

  public WsMessageDispatcher(
    List<WsEventHandler> handlers,
    WebSocketSessionRegistry sessionRegistry,
    ObjectMapper objectMapper
  ) {
    this.handlers = handlers;
    this.sessionRegistry = sessionRegistry;
    this.objectMapper = objectMapper;
  }

  public void dispatch(WebSocketSession session, UUID userId, String rawPayload) {
    WsEnvelope<JsonNode> envelope;
    try {
      JsonNode root = objectMapper.readTree(rawPayload);
      String type = root.path("type").asText("");
      JsonNode payload = root.path("payload");
      String requestId = root.hasNonNull("requestId") ? root.get("requestId").asText() : null;
      envelope = new WsEnvelope<>(type, payload, requestId, Instant.now());
    } catch (Exception e) {
      sendError(session, "INVALID_JSON", "Invalid WebSocket JSON payload", null);
      return;
    }

    if (envelope.type() == null || envelope.type().isBlank()) {
      sendError(session, "MISSING_TYPE", "WebSocket event type is required", envelope.requestId());
      return;
    }

    if ("ping".equals(envelope.type())) {
      sessionRegistry.sendToSession(session, WsEnvelope.of("pong", Map.of(), envelope.requestId()));
      return;
    }

    for (WsEventHandler handler : handlers) {
      if (handler.supports(envelope.type())) {
        try {
          handler.handle(session, userId, envelope);
        } catch (ResponseStatusException e) {
          String reason = e.getReason() != null ? e.getReason() : e.getStatusCode().toString();
          sendError(session, e.getStatusCode().toString(), reason, envelope.requestId());
        } catch (Exception e) {
          log.error("Unhandled WebSocket error for event {}: {}", envelope.type(), e.getMessage(), e);
          sendError(session, "INTERNAL_ERROR", "Unexpected error processing WebSocket event", envelope.requestId());
        }
        return;
      }
    }

    sendError(session, "UNSUPPORTED_EVENT", "Unsupported WebSocket event type: " + envelope.type(), envelope.requestId());
  }

  private void sendError(WebSocketSession session, String code, String message, String requestId) {
    sessionRegistry.sendToSession(
      session,
      WsEnvelope.of("ws.error", Map.of("code", code, "message", message), requestId)
    );
  }
}

