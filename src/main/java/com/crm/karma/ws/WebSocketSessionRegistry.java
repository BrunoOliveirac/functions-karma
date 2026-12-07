package com.crm.karma.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketSessionRegistry {

  private static final Logger log = LoggerFactory.getLogger(WebSocketSessionRegistry.class);

  private final ConcurrentHashMap<UUID, Set<WebSocketSession>> sessionsByUser = new ConcurrentHashMap<>();
  private final ObjectMapper objectMapper;

  public WebSocketSessionRegistry(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public void register(UUID userId, WebSocketSession session) {
    sessionsByUser.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
  }

  public void unregister(UUID userId, WebSocketSession session) {
    Set<WebSocketSession> sessions = sessionsByUser.get(userId);
    if (sessions == null) {
      return;
    }

    sessions.remove(session);
    if (sessions.isEmpty()) {
      sessionsByUser.remove(userId, sessions);
    }
  }

  public void sendToUser(UUID userId, WsEnvelope<?> envelope) {
    if (userId == null) {
      return;
    }

    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCommit() {
          deliverNow(userId, envelope);
        }
      });
      return;
    }

    deliverNow(userId, envelope);
  }

  public void sendToUsers(Collection<UUID> userIds, WsEnvelope<?> envelope) {
    for (UUID userId : userIds) {
      sendToUser(userId, envelope);
    }
  }

  public void sendToSession(WebSocketSession session, WsEnvelope<?> envelope) {
    if (session == null || !session.isOpen()) {
      return;
    }

    try {
      String json = objectMapper.writeValueAsString(envelope);
      sendTextSynchronized(session, json);
    } catch (Exception e) {
      log.warn("Failed to serialize WebSocket message for session {}: {}", session.getId(), e.getMessage());
    }
  }

  private void deliverNow(UUID userId, WsEnvelope<?> envelope) {
    Set<WebSocketSession> sessions = sessionsByUser.get(userId);
    if (sessions == null || sessions.isEmpty()) {
      return;
    }

    String json;
    try {
      json = objectMapper.writeValueAsString(envelope);
    } catch (Exception e) {
      log.warn("Failed to serialize WebSocket envelope {}: {}", envelope.type(), e.getMessage());
      return;
    }

    for (WebSocketSession session : sessions) {
      if (!session.isOpen()) {
        unregister(userId, session);
        continue;
      }

      if (!sendTextSynchronized(session, json)) {
        unregister(userId, session);
      }
    }
  }

  private boolean sendTextSynchronized(WebSocketSession session, String json) {
    synchronized (session) {
      if (!session.isOpen()) {
        return false;
      }
      try {
        session.sendMessage(new TextMessage(json));
        return true;
      } catch (IOException | IllegalStateException e) {
        log.debug("Failed to send WebSocket message to session {}: {}", session.getId(), e.getMessage());
        return false;
      }
    }
  }
}

