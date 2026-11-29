package com.crm.karma.handlers;

import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class EchoWebSocketHandler extends TextWebSocketHandler {

  @Override
  public void afterConnectionEstablished(WebSocketSession session) throws Exception {
    session.sendMessage(new TextMessage("Connected to the API!"));
  }

  @Override
  protected void handleTextMessage(
      WebSocketSession session,
      TextMessage message
  ) throws Exception {
    String payload = message.getPayload();
    session.sendMessage(new TextMessage("Server echo: " + payload));
  }

  @Override
  public void afterConnectionClosed(
      WebSocketSession session,
      @NonNull CloseStatus status
  ) {
    System.out.println("Connection closed: " + session.getId());
  }
}