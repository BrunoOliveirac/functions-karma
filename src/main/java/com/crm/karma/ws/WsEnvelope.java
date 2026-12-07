package com.crm.karma.ws;

import java.time.Instant;

public record WsEnvelope<T>(
  String type,
  T payload,
  String requestId,
  Instant timestamp
) {

  public static <T> WsEnvelope<T> of(String type, T payload) {
    return new WsEnvelope<>(type, payload, null, Instant.now());
  }

  public static <T> WsEnvelope<T> of(String type, T payload, String requestId) {
    return new WsEnvelope<>(type, payload, requestId, Instant.now());
  }
}

