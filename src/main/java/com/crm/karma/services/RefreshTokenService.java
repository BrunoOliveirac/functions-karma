package com.crm.karma.services;

import com.crm.karma.models.RefreshToken;
import com.crm.karma.models.User;
import com.crm.karma.repositories.RefreshTokenRepository;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.responses.AuthTokensResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Manages opaque refresh tokens stored as SHA-256 hashes in PostgreSQL with
 * rotation and token-family theft detection.
 */
@Service
@Transactional(readOnly = true)
public class RefreshTokenService {

  private static final int RAW_TOKEN_BYTES = 32;
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private final RefreshTokenRepository refreshTokenRepository;
  private final UserRepository userRepository;
  private final JwtService jwtService;
  private final Duration refreshTokenTtl;

  public RefreshTokenService(
    RefreshTokenRepository refreshTokenRepository,
    UserRepository userRepository,
    JwtService jwtService,
    @Value("${jwt.refresh-token-expiration-days:14}") long refreshTokenExpirationDays
  ) {
    this.refreshTokenRepository = refreshTokenRepository;
    this.userRepository = userRepository;
    this.jwtService = jwtService;
    this.refreshTokenTtl = Duration.ofDays(refreshTokenExpirationDays);
  }

  /**
   * Creates a new session family and issues a fresh access + refresh token pair for the user.
   *
   * @param user Authenticated active user
   * @return Issued access and refresh tokens with lifetimes in seconds
   */
  @Transactional
  public AuthTokensResponse issueTokenPair(User user) {
    return issueTokenPair(user, UUID.randomUUID());
  }

  /**
   * Rotates a refresh token: marks the presented token as used and issues a new pair
   * in the same family. If an already-used or revoked token is presented, revokes the
   * entire family (theft detection) and commits the revocation before returning 401.
   *
   * @param rawRefreshToken Opaque refresh token presented by the client
   * @return Freshly rotated access and refresh token pair
   * @throws ResponseStatusException 401 UNAUTHORIZED when invalid, reused, revoked, or expired
   */
  @Transactional(noRollbackFor = ResponseStatusException.class)
  public AuthTokensResponse rotate(String rawRefreshToken) {
    if (!StringUtils.hasText(rawRefreshToken)) {
      throw unauthorized("Invalid refresh token");
    }

    String tokenHash = hashToken(rawRefreshToken);
    RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
      .orElseThrow(() -> unauthorized("Invalid refresh token"));

    Instant now = Instant.now();

    if (stored.getUsedAt() != null || stored.getRevokedAt() != null) {
      refreshTokenRepository.revokeFamily(stored.getFamilyId(), now);
      throw unauthorized("Refresh token reuse detected");
    }

    if (stored.getExpiresAt().isBefore(now)) {
      stored.setRevokedAt(now);
      refreshTokenRepository.save(stored);
      throw unauthorized("Refresh token expired");
    }

    User user = requireActiveUser(stored.getUserId(), stored.getFamilyId(), now);

    String nextRawToken = generateOpaqueToken();
    String nextHash = hashToken(nextRawToken);

    stored.setUsedAt(now);
    stored.setReplacedByHash(nextHash);
    refreshTokenRepository.save(stored);

    saveRefreshToken(user.getId(), stored.getFamilyId(), nextHash, now);

    String accessToken = jwtService.generateAccessToken(user.getEmail(), List.of(user.getType()));

    return new AuthTokensResponse(
      accessToken,
      nextRawToken,
      jwtService.getAccessTokenExpirationSeconds(),
      refreshTokenTtl.toSeconds()
    );
  }

  /**
   * Revokes the entire session family associated with the given refresh token.
   * Idempotent: unknown or blank tokens are ignored.
   *
   * @param rawRefreshToken Opaque refresh token to revoke
   */
  @Transactional
  public void revokeByRawToken(String rawRefreshToken) {
    if (!StringUtils.hasText(rawRefreshToken)) {
      return;
    }

    refreshTokenRepository.findByTokenHash(hashToken(rawRefreshToken))
      .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now()));
  }

  /**
   * Revokes all active refresh token families belonging to a user (e.g., on e-mail or password change).
   *
   * @param userId Target user identifier
   */
  @Transactional
  public void revokeAllForUser(UUID userId) {
    refreshTokenRepository.revokeAllByUserId(userId, Instant.now());
  }

  /**
   * Daily cron job at 00:10 to purge expired refresh tokens from the database.
   */
  @Scheduled(cron = "0 10 0 * * *")
  @Transactional
  public void cleanupExpiredTokens() {
    refreshTokenRepository.deleteByExpiresAtBefore(Instant.now());
  }

  private AuthTokensResponse issueTokenPair(User user, UUID familyId) {
    Instant now = Instant.now();
    String rawRefreshToken = generateOpaqueToken();
    String tokenHash = hashToken(rawRefreshToken);

    saveRefreshToken(user.getId(), familyId, tokenHash, now);

    String accessToken = jwtService.generateAccessToken(user.getEmail(), List.of(user.getType()));

    return new AuthTokensResponse(
      accessToken,
      rawRefreshToken,
      jwtService.getAccessTokenExpirationSeconds(),
      refreshTokenTtl.toSeconds()
    );
  }

  private void saveRefreshToken(UUID userId, UUID familyId, String tokenHash, Instant now) {
    refreshTokenRepository.save(
      RefreshToken.builder()
        .userId(userId)
        .familyId(familyId)
        .tokenHash(tokenHash)
        .expiresAt(now.plus(refreshTokenTtl))
        .createdAt(now)
        .build()
    );
  }

  private User requireActiveUser(UUID userId, UUID familyId, Instant now) {
    User user = userRepository.findById(userId).orElse(null);

    if (user == null || !Boolean.TRUE.equals(user.getActive()) || user.getDeletedAt() != null) {
      refreshTokenRepository.revokeFamily(familyId, now);
      throw unauthorized("User account is inactive");
    }

    return user;
  }

  private String generateOpaqueToken() {
    byte[] bytes = new byte[RAW_TOKEN_BYTES];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private String hashToken(String token) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }

  private ResponseStatusException unauthorized(String reason) {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, reason);
  }
}

