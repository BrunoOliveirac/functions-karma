package com.crm.karma.services;

import com.crm.karma.models.User;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.requests.UpdateProfileRequest;
import com.crm.karma.responses.AuthTokensResponse;
import com.crm.karma.responses.ProfileResponse;
import com.crm.karma.utils.NormalizerImage;
import com.crm.karma.validations.Base64JpegValidator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ProfileService {

  private final UserService userService;
  private final RefreshTokenService refreshTokenService;
  private final UserRepository userRepository;
  private final PasswordService passwordService;
  private final CredentialService credentialService;
  private final TokenBlacklistService tokenBlacklistService;

  public ProfileService(
      UserService userService,
      RefreshTokenService refreshTokenService,
      UserRepository userRepository,
      PasswordService passwordService,
      CredentialService credentialService,
      TokenBlacklistService tokenBlacklistService) {
    this.userService = userService;
    this.refreshTokenService = refreshTokenService;
    this.userRepository = userRepository;
    this.passwordService = passwordService;
    this.credentialService = credentialService;
    this.tokenBlacklistService = tokenBlacklistService;
  }

  /**
   * Build the profile response for an authenticated user.
   *
   * @param email Authenticated user e-mail extracted from the JWT
   * @return Profile details including avatar when present
   */
  public ProfileResponse getProfile(String email) {
    return toResponse(requireActiveUser(email), null);
  }

  /**
   * Update the authenticated user's own profile. Avatar can only be changed here.
   * When e-mail or password changes, the current access token and all existing
   * refresh token families for the user are revoked, and a fresh token pair is
   * returned.
   *
   * @param email        Authenticated user e-mail extracted from the JWT
   * @param currentToken Current Bearer JWT to revoke when credentials change
   * @param request      Profile fields to update
   * @return Updated profile details (includes fresh tokens when credentials
   *         changed)
   */
  @Transactional
  public ProfileResponse updateProfile(
      String email,
      String currentToken,
      UpdateProfileRequest request) {
    Base64JpegValidator.decodeAndValidateJpeg(request.getAvatar(), false);
    User user = requireActiveUser(email);

    if (!StringUtils.hasText(request.getName())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
    }

    String nextEmail = request.getEmail().trim().toLowerCase();
    var existingUser = userRepository.findByEmailAndIdNot(nextEmail, user.getId());

    if (existingUser.isPresent()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "E-mail already exists!");
    }

    boolean emailChanged = !nextEmail.equals(user.getEmail());
    boolean passwordChanged = StringUtils.hasText(request.getPassword());

    user.setName(request.getName().trim());
    user.setEmail(nextEmail);

    if (request.getAvatar() != null) {
      user.setAvatar(NormalizerImage.normalizeImage(request.getAvatar()));
    }

    if (passwordChanged) {
      String hash = passwordService.hashPassword(request.getPassword());
      credentialService.updatePassword(user.getId(), hash);
    }

    User saved = userService.save(user);
    AuthTokensResponse tokens = null;

    if (emailChanged || passwordChanged) {
      tokenBlacklistService.revoke(currentToken);
      refreshTokenService.revokeAllForUser(saved.getId());
      tokens = refreshTokenService.issueTokenPair(saved);
    }

    return toResponse(saved, tokens);
  }

  private User requireActiveUser(String email) {
    User user = userService.getByEmail(email);

    if (user == null || !Boolean.TRUE.equals(user.getActive()) || user.getDeletedAt() != null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found");
    }

    return user;
  }

  private ProfileResponse toResponse(
      User user,
      AuthTokensResponse tokens) {
    return new ProfileResponse(
        user.getId(),
        user.getName(),
        user.getEmail(),
        user.getAvatar(),
        user.getType(),
        tokens);
  }
}
