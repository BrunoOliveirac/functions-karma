package com.crm.karma.services;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class WsTicketService {

  public static final Duration DEFAULT_TTL = Duration.ofSeconds(30);

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

  public record WsTicketPrincipal(UUID userId, String email, List<String> roles) {
  }

  private final Cache<String, WsTicketPrincipal> tickets;

  public WsTicketService() {
    this(DEFAULT_TTL, Ticker.systemTicker());
  }

  WsTicketService(Duration ttl, Ticker ticker) {
    this.tickets = Caffeine.newBuilder()
        .expireAfterWrite(ttl)
        .maximumSize(10_000)
        .ticker(ticker)
        .build();
  }

  public String issue(UUID userId, String email, List<String> roles) {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    String ticket = BASE64_URL.encodeToString(bytes);

    tickets.put(ticket, new WsTicketPrincipal(userId, email, List.copyOf(roles)));
    return ticket;
  }

  public Optional<WsTicketPrincipal> consume(String ticket) {
    if (ticket == null || ticket.isBlank()) {
      return Optional.empty();
    }

    return Optional.ofNullable(tickets.asMap().remove(ticket));
  }
}

