package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.RefreshToken;
import com.crm.karma.models.User;
import com.crm.karma.repositories.RefreshTokenRepository;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.responses.AuthTokensResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

  @Mock
  private RefreshTokenRepository refreshTokenRepository;

  @Mock
  private UserRepository userRepository;

  @Mock
  private JwtService jwtService;

  private RefreshTokenService service;

  @BeforeEach
  void setUp() {
    service = new RefreshTokenService(refreshTokenRepository, userRepository, jwtService, 14L);
  }

  @Test
  void issueTokenPairPersistsHashedRefreshTokenAndReturnsPair() {
    UUID userId = UUID.randomUUID();
    User user = User.builder()
      .id(userId)
      .email("user@email.com")
      .type(UserType.USER)
      .active(true)
      .build();

    when(jwtService.generateAccessToken("user@email.com", List.of(UserType.USER))).thenReturn("access-jwt");
    when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);

    AuthTokensResponse response = service.issueTokenPair(user);

    assertEquals("access-jwt", response.accessToken());
    assertNotNull(response.refreshToken());
    assertEquals(900L, response.accessTokenExpiresIn());
    assertEquals(14L * 86400L, response.refreshTokenExpiresIn());

    ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
    verify(refreshTokenRepository).save(captor.capture());

    RefreshToken saved = captor.getValue();
    assertEquals(userId, saved.getUserId());
    assertNotNull(saved.getFamilyId());
    assertNotEquals(response.refreshToken(), saved.getTokenHash());
    assertEquals(64, saved.getTokenHash().length());
  }

  @Test
  void rotateMarksOldTokenUsedAndIssuesNewPairInSameFamily() {
    UUID userId = UUID.randomUUID();
    UUID familyId = UUID.randomUUID();

    RefreshToken stored = RefreshToken.builder()
      .id(UUID.randomUUID())
      .userId(userId)
      .familyId(familyId)
      .tokenHash("existing-hash")
      .expiresAt(Instant.now().plusSeconds(3600))
      .build();

    User user = User.builder()
      .id(userId)
      .email("user@email.com")
      .type(UserType.ADMIN)
      .active(true)
      .build();

    when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(stored));
    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(jwtService.generateAccessToken("user@email.com", List.of(UserType.ADMIN))).thenReturn("new-access-jwt");
    when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(900L);

    AuthTokensResponse rotated = service.rotate("raw-refresh-token");

    assertEquals("new-access-jwt", rotated.accessToken());
    assertNotNull(rotated.refreshToken());
    assertNotNull(stored.getUsedAt());
    assertNotNull(stored.getReplacedByHash());

    ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
    verify(refreshTokenRepository, times(2)).save(captor.capture());

    RefreshToken replacement = captor.getAllValues().get(1);
    assertEquals(familyId, replacement.getFamilyId());
    assertEquals(stored.getReplacedByHash(), replacement.getTokenHash());
  }

  @Test
  void rotateRevokesEntireFamilyWhenUsedTokenIsReplayed() {
    UUID familyId = UUID.randomUUID();

    RefreshToken alreadyUsed = RefreshToken.builder()
      .id(UUID.randomUUID())
      .userId(UUID.randomUUID())
      .familyId(familyId)
      .tokenHash("reused-hash")
      .usedAt(Instant.now().minusSeconds(60))
      .expiresAt(Instant.now().plusSeconds(3600))
      .build();

    when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(alreadyUsed));

    ResponseStatusException ex = assertThrows(
      ResponseStatusException.class,
      () -> service.rotate("reused-raw-token")
    );

    assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    verify(refreshTokenRepository).revokeFamily(eq(familyId), any(Instant.class));
  }

  @Test
  void rotateRejectsExpiredToken() {
    RefreshToken expired = RefreshToken.builder()
      .id(UUID.randomUUID())
      .userId(UUID.randomUUID())
      .familyId(UUID.randomUUID())
      .tokenHash("expired-hash")
      .expiresAt(Instant.now().minusSeconds(10))
      .build();

    when(refreshTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(expired));

    ResponseStatusException ex = assertThrows(
      ResponseStatusException.class,
      () -> service.rotate("expired-raw-token")
    );

    assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    assertNotNull(expired.getRevokedAt());
    verify(refreshTokenRepository).save(expired);
  }
}

