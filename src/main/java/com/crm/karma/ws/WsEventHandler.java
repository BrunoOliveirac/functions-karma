package com.crm.karma.ws;

import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

public interface WsEventHandler {

  boolean supports(String type);

  void handle(WebSocketSession session, UUID userId, WsEnvelope<JsonNode> envelope);
}

