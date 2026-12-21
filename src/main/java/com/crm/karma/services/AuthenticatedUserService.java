package com.crm.karma.services;

import com.crm.karma.models.User;
import com.crm.karma.repositories.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Resolves the authenticated {@link User} from Spring Security's {@link Authentication}
 * or {@link SecurityContextHolder}, ensuring controllers never trust client-supplied user IDs.
 */
@Service
@Transactional(readOnly = true)
public class AuthenticatedUserService {

  private final UserRepository userRepository;

  public AuthenticatedUserService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  /**
   * Resolve the authenticated active (non-deleted) user from the provided {@link Authentication}.
   *
   * @param authentication Spring Security authentication populated by the JWT filter
   * @return The authenticated {@link User}
   * @throws ResponseStatusException 401 Unauthorized when authentication is missing or user is deleted/unknown
   */
  public User requireUser(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized");
    }

    return userRepository.findByEmail(authentication.getName())
      .filter(user -> user.getDeletedAt() == null)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
  }

  /**
   * Resolve the authenticated active user from the current {@link SecurityContextHolder}.
   *
   * @return The authenticated {@link User}
   * @throws ResponseStatusException 401 Unauthorized when no authenticated user is present
   */
  public User requireCurrentUser() {
    return requireUser(SecurityContextHolder.getContext().getAuthentication());
  }

  /**
   * Resolve only the UUID of the authenticated user.
   *
   * @param authentication Spring Security authentication populated by the JWT filter
   * @return Authenticated user's UUID
   * @throws ResponseStatusException 401 Unauthorized when authentication is missing or invalid
   */
  public UUID requireUserId(Authentication authentication) {
    return requireUser(authentication).getId();
  }
}

