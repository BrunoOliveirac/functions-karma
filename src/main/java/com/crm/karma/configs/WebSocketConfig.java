package com.crm.karma.configs;

import com.crm.karma.handlers.AppWebSocketHandler;
import com.crm.karma.handlers.WebSocketAuthHandshakeInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

  private static final int MAX_WS_TEXT_BUFFER_BYTES = 6 * 1024 * 1024;

  private final String[] allowedOrigins;
  private final AppWebSocketHandler appWebSocketHandler;
  private final WebSocketAuthHandshakeInterceptor authHandshakeInterceptor;

  public WebSocketConfig(
      AppWebSocketHandler appWebSocketHandler,
      WebSocketAuthHandshakeInterceptor authHandshakeInterceptor,
      @Value("${app.websocket.allowed-origins:http://localhost:3000}") String[] allowedOrigins
  ) {
    this.allowedOrigins = allowedOrigins;
    this.appWebSocketHandler = appWebSocketHandler;
    this.authHandshakeInterceptor = authHandshakeInterceptor;
  }

  @Override
  public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
    registry.addHandler(appWebSocketHandler, "/ws")
        .addInterceptors(authHandshakeInterceptor)
        .setAllowedOrigins(allowedOrigins);
  }

  @Bean
  public ServletServerContainerFactoryBean createWebSocketContainer() {
    ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
    container.setMaxTextMessageBufferSize(MAX_WS_TEXT_BUFFER_BYTES);
    container.setMaxBinaryMessageBufferSize(MAX_WS_TEXT_BUFFER_BYTES);
    return container;
  }
}
