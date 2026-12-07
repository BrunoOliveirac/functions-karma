package com.crm.karma.handlers;

import com.crm.karma.services.WsTicketService;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;

@Component
public class WebSocketAuthHandshakeInterceptor implements HandshakeInterceptor {

  public static final String USER_ID_ATTR = "wsUserId";
  public static final String USER_EMAIL_ATTR = "wsUserEmail";
  public static final String USER_ROLES_ATTR = "wsUserRoles";

  private final WsTicketService wsTicketService;

  public WebSocketAuthHandshakeInterceptor(WsTicketService wsTicketService) {
    this.wsTicketService = wsTicketService;
  }

  @Override
  public boolean beforeHandshake(
      @NonNull ServerHttpRequest request,
      @NonNull ServerHttpResponse response,
      @NonNull WebSocketHandler wsHandler,
      @NonNull Map<String, Object> attributes
  ) {
    String ticket = UriComponentsBuilder.fromUri(request.getURI())
        .build()
        .getQueryParams()
        .getFirst("ticket");

    Optional<WsTicketService.WsTicketPrincipal> principal = wsTicketService.consume(ticket);

    if (principal.isEmpty()) {
      response.setStatusCode(HttpStatus.UNAUTHORIZED);
      return false;
    }

    attributes.put(USER_ID_ATTR, principal.get().userId());
    attributes.put(USER_EMAIL_ATTR, principal.get().email());
    attributes.put(USER_ROLES_ATTR, principal.get().roles());
    return true;
  }

  @Override
  public void afterHandshake(
      @NonNull ServerHttpRequest request,
      @NonNull ServerHttpResponse response,
      @NonNull WebSocketHandler wsHandler,
      @Nullable Exception exception
  ) {
  }
}

