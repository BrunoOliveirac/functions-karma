package com.crm.karma.handlers;

import com.crm.karma.services.WsTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.socket.WebSocketHandler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class WebSocketAuthHandshakeInterceptorTest {

  private WsTicketService ticketService;
  private WebSocketAuthHandshakeInterceptor interceptor;
  private WebSocketHandler handler;

  @BeforeEach
  void setUp() {
    ticketService = new WsTicketService();
    interceptor = new WebSocketAuthHandshakeInterceptor(ticketService);
    handler = mock(WebSocketHandler.class);
  }

  @Test
  void rejectsHandshakeWhenTicketIsMissing() {
    MockHttpServletRequest servletRequest = new MockHttpServletRequest("GET", "/ws");
    MockHttpServletResponse servletResponse = new MockHttpServletResponse();
    Map<String, Object> attributes = new HashMap<>();

    boolean allowed = interceptor.beforeHandshake(
        new ServletServerHttpRequest(servletRequest),
        new ServletServerHttpResponse(servletResponse),
        handler,
        attributes
    );

    assertFalse(allowed);
    assertEquals(HttpStatus.UNAUTHORIZED.value(), servletResponse.getStatus());
    assertTrue(attributes.isEmpty());
  }

  @Test
  void rejectsHandshakeWhenTicketIsInvalid() {
    MockHttpServletRequest servletRequest = new MockHttpServletRequest("GET", "/ws");
    servletRequest.setQueryString("ticket=invalid-ticket");
    MockHttpServletResponse servletResponse = new MockHttpServletResponse();
    Map<String, Object> attributes = new HashMap<>();

    boolean allowed = interceptor.beforeHandshake(
        new ServletServerHttpRequest(servletRequest),
        new ServletServerHttpResponse(servletResponse),
        handler,
        attributes
    );

    assertFalse(allowed);
    assertEquals(HttpStatus.UNAUTHORIZED.value(), servletResponse.getStatus());
    assertTrue(attributes.isEmpty());
  }

  @Test
  void acceptsValidTicketOnceAndPopulatesSessionAttributes() {
    UUID userId = UUID.randomUUID();
    String ticket = ticketService.issue(userId, "admin@karma.com", List.of("ROLE_ADMIN"));

    MockHttpServletRequest firstRequest = new MockHttpServletRequest("GET", "/ws");
    firstRequest.setQueryString("ticket=" + ticket);
    MockHttpServletResponse firstResponse = new MockHttpServletResponse();
    Map<String, Object> firstAttributes = new HashMap<>();

    boolean firstAllowed = interceptor.beforeHandshake(
        new ServletServerHttpRequest(firstRequest),
        new ServletServerHttpResponse(firstResponse),
        handler,
        firstAttributes
    );

    assertTrue(firstAllowed);
    assertEquals(userId, firstAttributes.get(WebSocketAuthHandshakeInterceptor.USER_ID_ATTR));
    assertEquals("admin@karma.com", firstAttributes.get(WebSocketAuthHandshakeInterceptor.USER_EMAIL_ATTR));
    assertEquals(List.of("ROLE_ADMIN"), firstAttributes.get(WebSocketAuthHandshakeInterceptor.USER_ROLES_ATTR));

    MockHttpServletRequest replayRequest = new MockHttpServletRequest("GET", "/ws");
    replayRequest.setQueryString("ticket=" + ticket);
    MockHttpServletResponse replayResponse = new MockHttpServletResponse();
    Map<String, Object> replayAttributes = new HashMap<>();

    boolean replayAllowed = interceptor.beforeHandshake(
        new ServletServerHttpRequest(replayRequest),
        new ServletServerHttpResponse(replayResponse),
        handler,
        replayAttributes
    );

    assertFalse(replayAllowed);
    assertEquals(HttpStatus.UNAUTHORIZED.value(), replayResponse.getStatus());
    assertTrue(replayAttributes.isEmpty());
  }
}

