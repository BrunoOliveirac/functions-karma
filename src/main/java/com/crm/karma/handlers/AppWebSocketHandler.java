package com.crm.karma.handlers;

import com.crm.karma.ws.WebSocketSessionRegistry;
import com.crm.karma.ws.WsEnvelope;
import com.crm.karma.ws.WsMessageDispatcher;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.UUID;

@Component
public class AppWebSocketHandler extends TextWebSocketHandler {

  private final WebSocketSessionRegistry sessionRegistry;
  private final WsMessageDispatcher dispatcher;

  public AppWebSocketHandler(
    WebSocketSessionRegistry sessionRegistry,
    WsMessageDispatcher dispatcher
  ) {
    this.sessionRegistry = sessionRegistry;
    this.dispatcher = dispatcher;
  }

  @Override
  public void afterConnectionEstablished(@NonNull WebSocketSession session) throws Exception {
    UUID userId = extractUserId(session);
    if (userId == null) {
      session.close(CloseStatus.POLICY_VIOLATION);
      return;
    }

    sessionRegistry.register(userId, session);
    sessionRegistry.sendToSession(session, WsEnvelope.of("ws.connected", Map.of("userId", userId)));
  }

  @Override
  protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
    UUID userId = extractUserId(session);
    if (userId == null) {
      return;
    }

    dispatcher.dispatch(session, userId, message.getPayload());
  }

  @Override
  public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
    UUID userId = extractUserId(session);
    if (userId != null) {
      sessionRegistry.unregister(userId, session);
    }
  }

  @Override
  public void handleTransportError(@NonNull WebSocketSession session, @NonNull Throwable exception) {
    UUID userId = extractUserId(session);
    if (userId != null) {
      sessionRegistry.unregister(userId, session);
    }
  }

  private UUID extractUserId(WebSocketSession session) {
    Object attr = session.getAttributes().get(WebSocketAuthHandshakeInterceptor.USER_ID_ATTR);
    return attr instanceof UUID uuid ? uuid : null;
  }
}

