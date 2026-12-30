package com.crm.karma.utils;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CursorCodecTest {

  @Test
  void encodeAndDecodeRoundTripPreservesInstantAndUuid() {
    Instant createdAt = Instant.parse("2026-12-30T12:34:56.789123Z");
    UUID id = UUID.randomUUID();

    String encoded = CursorCodec.encode(createdAt, id);
    Optional<CursorCodec.KeysetCursor> decoded = CursorCodec.decode(encoded);

    assertTrue(decoded.isPresent());
    assertEquals(createdAt, decoded.get().createdAt());
    assertEquals(id, decoded.get().id());
  }

  @Test
  void decodeReturnsEmptyForNullOrBlank() {
    assertTrue(CursorCodec.decode(null).isEmpty());
    assertTrue(CursorCodec.decode("").isEmpty());
    assertTrue(CursorCodec.decode("   ").isEmpty());
  }

  @Test
  void decodeThrowsBadRequestForMalformedCursor() {
    ResponseStatusException ex = assertThrows(
      ResponseStatusException.class,
      () -> CursorCodec.decode("not-a-valid-cursor!!!")
    );

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
  }
}

