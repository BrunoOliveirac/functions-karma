package com.crm.karma.controllers;

import com.crm.karma.enums.UserType;
import com.crm.karma.exceptions.ConflictException;
import com.crm.karma.models.Credential;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth")
public class AuthController {

  public static final String ACCOUNT_LOCKED_DETAIL =
    "Account temporarily locked due to too many failed login attempts!";

  private final RefreshTokenService refreshTokenService;
  private final UserService userService;
  private final PasswordService passwordService;
  private final CredentialService credentialService;
  private final TokenBlacklistService tokenBlacklistService;

  public AuthController(
    RefreshTokenService refreshTokenService,
    UserService userService,
    PasswordService passwordService,
    CredentialService credentialService,
    TokenBlacklistService tokenBlacklistService
  ) {
    this.refreshTokenService = refreshTokenService;
    this.userService = userService;
    this.passwordService = passwordService;
    this.credentialService = credentialService;
    this.tokenBlacklistService = tokenBlacklistService;
  }

  /**
   * Authenticates the user in the system and issues an access + refresh token pair.
   * Allows up to {@link UserService#MAX_LOGIN_ATTEMPTS} consecutive failures;
   * afterwards the account is locked for {@link UserService#LOGIN_LOCK_DURATION}.
   *
   * @param request The object with e-mail and password data
   * @return Issued access and refresh tokens when successful.
   *         UNAUTHORIZED for invalid credentials;
   *         TOO_MANY_REQUESTS when the account is locked.
   */
  @Operation(summary = "Login an user")
  @PostMapping("/login")
  public AuthTokensResponse login(@Valid @RequestBody LoginRequest request) {
    User user = userService.getByEmail(request.getEmail());

    if (user == null || !Boolean.TRUE.equals(user.getActive())) {
      throw new ResponseStatusException(
        HttpStatus.UNAUTHORIZED,
        "E-mail or password are incorrect!"
      );
    }

    if (userService.isLoginLocked(user)) {
      throw new ResponseStatusException(
        HttpStatus.TOO_MANY_REQUESTS,
        ACCOUNT_LOCKED_DETAIL
      );
    }

    userService.clearExpiredLoginLock(user);
    Credential credential = credentialService.getByUserId(user.getId());

    if (
      credential == null || !passwordService.matches(request.getPassword(), credential.getHash())
    ) {
      boolean locked = userService.registerFailedLogin(user);

      if (locked) {
        throw new ResponseStatusException(
          HttpStatus.TOO_MANY_REQUESTS,
          ACCOUNT_LOCKED_DETAIL
        );
      }

      throw new ResponseStatusException(
        HttpStatus.UNAUTHORIZED,
        "E-mail or password are incorrect!"
      );
    }

    userService.resetLoginAttempts(user);

    return refreshTokenService.issueTokenPair(user);
  }

  /**
   * Rotates a valid refresh token and issues a fresh access + refresh token pair.
   * Reusing an already-rotated or revoked refresh token revokes the entire session family.
   *
   * @param request Request containing the current opaque refresh token
   * @return Freshly rotated access and refresh token pair
   */
  @Operation(summary = "Rotate refresh token and issue a new token pair")
  @PostMapping("/refresh")
  public AuthTokensResponse refresh(@Valid @RequestBody RefreshRequest request) {
    return refreshTokenService.rotate(request.refreshToken());
  }

  /**
   * Invalidates the current access token and revokes the refresh token family.
   * Idempotent: missing, invalid, or expired tokens are ignored and still return NO_CONTENT.
   *
   * @param authHeader Optional Authorization header with the Bearer access token
   * @param request    Optional logout payload with the refresh token
   */
  @Operation(summary = "Logout and revoke the current session tokens")
  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(
    @RequestHeader(value = "Authorization", required = false) String authHeader,
    @RequestBody(required = false) LogoutRequest request
  ) {
    if (authHeader != null && authHeader.startsWith("Bearer ")) {
      String token = authHeader.substring(7);

      try {
        tokenBlacklistService.revoke(token);
      } catch (Exception ignored) {
        // Access token already expired or invalid — nothing left to revoke.
      }
    }

    if (request != null && request.refreshToken() != null) {
      try {
        refreshTokenService.revokeByRawToken(request.refreshToken());
      } catch (Exception ignored) {
        // Refresh token unknown or already revoked.
      }
    }
  }

  /**
   * Create a new user and sign them in with a fresh access + refresh token pair.
   *
   * @param request An object with name, email, and password attributes
   * @return Issued access and refresh token pair when successful
   * @throws ConflictException 409 Conflict when a user with the provided e-mail already exists
   */
  @Transactional
  @Operation(summary = "Create a new user")
  @PostMapping("/register")
  public AuthTokensResponse register(@Valid @RequestBody RegisterRequest request) {
    User existsUser = userService.getByEmail(request.getEmail());

    if (existsUser != null) {
      throw new ConflictException("E-mail already exists!", "EMAIL_ALREADY_EXISTS");
    }

    User newUser = User.builder()
      .name(request.getName())
      .email(request.getEmail())
      .type(UserType.USER).build();

    User createdUser = userService.add(newUser);

    String hash = passwordService.hashPassword(request.getPassword());
    credentialService.add(hash, createdUser.getId());

    return refreshTokenService.issueTokenPair(createdUser);
  }
}
