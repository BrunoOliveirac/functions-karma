package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.IncorrectClaimException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

  private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

  @Test
  void generatesShortLivedAccessTokenWithStandardClaims() {
    JwtService jwtService = new JwtService(SECRET, 900_000L, "karma-api", "karma-panel");

    String token = jwtService.generateAccessToken("user@email.com", List.of(UserType.ADMIN));
    Claims claims = jwtService.parseClaims(token);

    assertEquals("user@email.com", jwtService.extractEmail(claims));
    assertEquals(List.of(UserType.ADMIN), jwtService.extractRoles(claims));
    assertNotNull(jwtService.extractJti(claims));
    assertEquals("karma-api", claims.getIssuer());
    assertTrue(claims.getAudience().contains("karma-panel"));

    long lifetimeSeconds = Duration.between(
      claims.getIssuedAt().toInstant(),
      claims.getExpiration().toInstant()
    ).toSeconds();

    assertEquals(900L, lifetimeSeconds);
    assertTrue(claims.getExpiration().toInstant().isAfter(Instant.now()));
  }

  @Test
  void rejectsTokenWithMismatchedIssuerOrAudience() {
    JwtService issuerService = new JwtService(SECRET, 900_000L, "other-api", "karma-panel");
    JwtService verifierService = new JwtService(SECRET, 900_000L, "karma-api", "karma-panel");

    String token = issuerService.generateAccessToken("user@email.com", List.of(UserType.USER));

    assertThrows(IncorrectClaimException.class, () -> verifierService.parseClaims(token));
  }
}

