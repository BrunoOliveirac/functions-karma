package com.crm.karma.controllers;

import com.crm.karma.exceptions.ConflictException;
import com.crm.karma.filters.RateLimitFilter;
import com.crm.karma.models.User;
import com.crm.karma.requests.LoginRequest;
import com.crm.karma.requests.LogoutRequest;
import com.crm.karma.requests.RefreshRequest;
import com.crm.karma.requests.RegisterRequest;
import com.crm.karma.responses.AuthTokensResponse;
import com.crm.karma.services.CredentialService;
import com.crm.karma.services.PasswordService;
import com.crm.karma.services.RefreshTokenService;
import com.crm.karma.services.TokenBlacklistService;
import com.crm.karma.services.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerLoginLockTest {

  @Mock
  private RefreshTokenService refreshTokenService;

  @Mock
  private UserService userService;

  @Mock
  private PasswordService passwordService;

  @Mock
  private CredentialService credentialService;

  @Mock
  private TokenBlacklistService tokenBlacklistService;

  @InjectMocks
  private AuthController authController;

  @Test
  void lockedAccountKeepsItsOwn429ApartFromTheRequestRateLimit() {
    User user = User.builder().email("user@email.com").active(true).build();
    LoginRequest request = mock(LoginRequest.class);
    when(request.getEmail()).thenReturn("user@email.com");
    when(userService.getByEmail("user@email.com")).thenReturn(user);
    when(userService.isLoginLocked(user)).thenReturn(true);

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> authController.login(request)
    );

    assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
    assertEquals(AuthController.ACCOUNT_LOCKED_DETAIL, exception.getReason());
    assertNotEquals(RateLimitFilter.RATE_LIMIT_DETAIL, exception.getReason());
  }

  @Test
  void registerThrowsConflictWhenEmailAlreadyExists() {
    User existingUser = User.builder().email("duplicate@email.com").build();
    RegisterRequest request = mock(RegisterRequest.class);
    when(request.getEmail()).thenReturn("duplicate@email.com");
    when(userService.getByEmail("duplicate@email.com")).thenReturn(existingUser);

    ConflictException exception = assertThrows(
      ConflictException.class,
      () -> authController.register(request)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    assertEquals("EMAIL_ALREADY_EXISTS", exception.getCode());
    assertEquals("E-mail already exists!", exception.getMessage());
  }

  @Test
  void refreshDelegatesRotationToRefreshTokenService() {
    AuthTokensResponse pair = new AuthTokensResponse("access", "refresh-2", 900L, 1209600L);
    when(refreshTokenService.rotate("refresh-1")).thenReturn(pair);

    AuthTokensResponse response = authController.refresh(new RefreshRequest("refresh-1"));

    assertEquals(pair, response);
  }

  @Test
  void logoutRevokesAccessAndRefreshTokens() {
    authController.logout("Bearer access-jwt", new LogoutRequest("refresh-token"));

    verify(tokenBlacklistService).revoke("access-jwt");
    verify(refreshTokenService).revokeByRawToken("refresh-token");
  }
}
