package com.crm.karma.utils;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Encodes and decodes opaque keyset pagination cursors composed of
 * {@code (createdAt, id)}.
 */
public final class CursorCodec {

  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

  private CursorCodec() {
  }

  public record KeysetCursor(Instant createdAt, UUID id) {
  }

  /**
   * Encode a keyset tuple into an opaque URL-safe cursor string.
   */
  public static String encode(Instant createdAt, UUID id) {
    if (createdAt == null || id == null) {
      return null;
    }

    String raw = createdAt + "|" + id;
    return ENCODER.encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Decode an opaque cursor string into a {@link KeysetCursor}.
   *
   * @throws ResponseStatusException 400 Bad Request when a non-blank cursor is
   *                                 malformed
   */
  public static Optional<KeysetCursor> decode(String cursor) {
    if (cursor == null || cursor.isBlank()) {
      return Optional.empty();
    }

    try {
      String decoded = new String(DECODER.decode(cursor.trim()), StandardCharsets.UTF_8);
      String[] parts = decoded.split("\\|", -1);

      if (parts.length != 2) {
        throw new IllegalArgumentException("Unexpected cursor format");
      }

      return Optional.of(new KeysetCursor(Instant.parse(parts[0]), UUID.fromString(parts[1])));
    } catch (RuntimeException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cursor", ex);
    }
  }
}
