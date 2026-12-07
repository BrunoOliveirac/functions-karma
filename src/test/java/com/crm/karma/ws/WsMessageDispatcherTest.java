package com.crm.karma.ws;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WsMessageDispatcherTest {

  @Mock
  private WsEventHandler handler;

  @Mock
  private WebSocketSessionRegistry sessionRegistry;

  @Mock
  private WebSocketSession session;

  private WsMessageDispatcher dispatcher;

  @BeforeEach
  void setUp() {
    dispatcher = new WsMessageDispatcher(List.of(handler), sessionRegistry, new ObjectMapper());
  }

  @Test
  void respondsPongOnPingEvent() {
    UUID userId = UUID.randomUUID();
    dispatcher.dispatch(session, userId, "{\"type\":\"ping\",\"requestId\":\"r1\"}");

    ArgumentCaptor<WsEnvelope<?>> captor = ArgumentCaptor.forClass(WsEnvelope.class);
    verify(sessionRegistry).sendToSession(eq(session), captor.capture());
    assertEquals("pong", captor.getValue().type());
    assertEquals("r1", captor.getValue().requestId());
  }

  @Test
  void routesSupportedEventToMatchingHandler() {
    UUID userId = UUID.randomUUID();
    when(handler.supports("chat.read")).thenReturn(true);

    dispatcher.dispatch(session, userId, "{\"type\":\"chat.read\",\"payload\":{\"chatId\":\"123\"}}");

    verify(handler).handle(eq(session), eq(userId), any(WsEnvelope.class));
  }

  @Test
  void returnsErrorOnUnsupportedEvent() {
    UUID userId = UUID.randomUUID();
    when(handler.supports("unknown.event")).thenReturn(false);

    dispatcher.dispatch(session, userId, "{\"type\":\"unknown.event\"}");

    ArgumentCaptor<WsEnvelope<?>> captor = ArgumentCaptor.forClass(WsEnvelope.class);
    verify(sessionRegistry).sendToSession(eq(session), captor.capture());
    assertEquals("ws.error", captor.getValue().type());
  }
}

