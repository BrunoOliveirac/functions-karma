package com.crm.karma.services;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WsTicketServiceTest {

  @Test
  void issuedTicketCanBeConsumedOnce() {
    WsTicketService service = new WsTicketService();
    UUID userId = UUID.randomUUID();

    String ticket = service.issue(userId, "support@karma.com", List.of("ROLE_SUPPORT"));
    assertFalse(ticket.isBlank());

    Optional<WsTicketService.WsTicketPrincipal> first = service.consume(ticket);
    assertTrue(first.isPresent());
    assertEquals(userId, first.get().userId());
    assertEquals("support@karma.com", first.get().email());
    assertEquals(List.of("ROLE_SUPPORT"), first.get().roles());

    assertTrue(service.consume(ticket).isEmpty());
  }

  @Test
  void expiredTicketCannotBeConsumed() {
    AtomicLong nowNanos = new AtomicLong(0L);
    WsTicketService service = new WsTicketService(Duration.ofSeconds(30), nowNanos::get);

    String ticket = service.issue(UUID.randomUUID(), "user@karma.com", List.of("ROLE_USER"));

    nowNanos.addAndGet(Duration.ofSeconds(31).toNanos());

    assertTrue(service.consume(ticket).isEmpty());
  }

  @Test
  void blankOrUnknownTicketReturnsEmpty() {
    WsTicketService service = new WsTicketService();

    assertTrue(service.consume(null).isEmpty());
    assertTrue(service.consume("").isEmpty());
    assertTrue(service.consume("   ").isEmpty());
    assertTrue(service.consume("unknown-ticket").isEmpty());
  }
}

