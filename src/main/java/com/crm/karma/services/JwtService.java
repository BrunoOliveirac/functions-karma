package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Issues and validates short-lived JWT access tokens with standard claims
 * ({@code jti}, {@code iss}, {@code aud}, {@code sub}, {@code roles}, {@code iat}, {@code exp}).
 */
@Service
public class JwtService {

  private final SecretKey signingKey;
  private final long accessTokenExpirationMs;
  private final String issuer;
  private final String audience;

  public JwtService(
    @Value("${jwt.secret}") String secretKey,
    @Value("${jwt.access-token-expiration-ms:900000}") long accessTokenExpirationMs,
    @Value("${jwt.issuer:karma-api}") String issuer,
    @Value("${jwt.audience:karma-panel}") String audience
  ) {
    this.signingKey = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    this.accessTokenExpirationMs = accessTokenExpirationMs;
    this.issuer = issuer;
    this.audience = audience;
  }

  /**
   * Generates a signed short-lived access token for the given user e-mail and roles.
   *
   * @param email User e-mail stored in the {@code sub} claim
   * @param roles User roles stored in the {@code roles} claim
   * @return Compact JWS string
   */
  public String generateAccessToken(String email, List<UserType> roles) {
    Instant now = Instant.now();
    Instant expiresAt = now.plusMillis(accessTokenExpirationMs);

    List<String> roleNames = roles.stream()
      .map(Enum::name)
      .toList();

    return Jwts.builder()
      .id(UUID.randomUUID().toString())
      .issuer(issuer)
      .audience().add(audience).and()
      .subject(email)
      .claim("roles", roleNames)
      .issuedAt(Date.from(now))
      .expiration(Date.from(expiresAt))
      .signWith(signingKey)
      .compact();
  }

  /**
   * Parses and validates a signed JWT once, verifying signature, expiration, issuer, and audience.
   *
   * @param token Compact JWS string
   * @return Verified JWT {@link Claims}
   */
  public Claims parseClaims(String token) {
    return Jwts.parser()
      .verifyWith(signingKey)
      .requireIssuer(issuer)
      .requireAudience(audience)
      .build()
      .parseSignedClaims(token)
      .getPayload();
  }

  /**
   * Extracts the user e-mail ({@code sub}) from already parsed claims.
   *
   * @param claims Verified JWT claims
   * @return User e-mail
   */
  public String extractEmail(Claims claims) {
    return claims.getSubject();
  }

  /**
   * Extracts the user e-mail ({@code sub}) by parsing the token.
   *
   * @param token Compact JWS string
   * @return User e-mail
   */
  public String extractEmail(String token) {
    return extractEmail(parseClaims(token));
  }

  /**
   * Extracts the JWT ID ({@code jti}) from already parsed claims.
   *
   * @param claims Verified JWT claims
   * @return Token identifier
   */
  public String extractJti(Claims claims) {
    return claims.getId();
  }

  /**
   * Extracts the expiration timestamp from already parsed claims.
   *
   * @param claims Verified JWT claims
   * @return Expiration date
   */
  public Date extractExpiration(Claims claims) {
    return claims.getExpiration();
  }

  /**
   * Extracts the expiration timestamp by parsing the token.
   *
   * @param token Compact JWS string
   * @return Expiration date
   */
  public Date extractExpiration(String token) {
    return extractExpiration(parseClaims(token));
  }

  /**
   * Extracts user roles from already parsed claims without re-parsing the JWT.
   *
   * @param claims Verified JWT claims
   * @return List of {@link UserType} roles
   */
  public List<UserType> extractRoles(Claims claims) {
    List<?> roles = claims.get("roles", List.class);

    if (roles == null) {
      return List.of();
    }

    return roles.stream()
      .map(Object::toString)
      .map(UserType::valueOf)
      .toList();
  }

  /**
   * Returns the configured access token lifetime in whole seconds.
   *
   * @return Lifetime in seconds
   */
  public long getAccessTokenExpirationSeconds() {
    return Math.max(1L, accessTokenExpirationMs / 1000L);
  }
}
