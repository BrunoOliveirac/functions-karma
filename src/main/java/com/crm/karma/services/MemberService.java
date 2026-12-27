package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.Credential;
import com.crm.karma.models.User;
import com.crm.karma.models.UserMember;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.requests.CreateMemberRequest;
import com.crm.karma.responses.StatusResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic for creating and managing {@link UserType#MEMBER} accounts linked to an owning user.
 */
@Service
@Transactional(readOnly = true)
public class MemberService {

  private final UserService userService;
  private final UserRepository userRepository;
  private final PasswordService passwordService;
  private final CredentialService credentialService;
  private final UserMemberService userMemberService;
  private final ProjectMemberService projectMemberService;

  public MemberService(
    UserService userService,
    UserRepository userRepository,
    PasswordService passwordService,
    CredentialService credentialService,
    UserMemberService userMemberService,
    ProjectMemberService projectMemberService
  ) {
    this.userService = userService;
    this.userRepository = userRepository;
    this.passwordService = passwordService;
    this.credentialService = credentialService;
    this.userMemberService = userMemberService;
    this.projectMemberService = projectMemberService;
  }

  /**
   * Fetch an active member that is explicitly linked to {@code ownerId}.
   *
   * @param memberId Target member UUID
   * @param ownerId  Authenticated owning user UUID
   * @return The linked member
   * @throws ResponseStatusException 403 Forbidden if not linked, or 404 Not Found if member does not exist
   */
  public User getLinkedMember(UUID memberId, UUID ownerId) {
    if (userMemberService.findByMemberIdAndUserId(memberId, ownerId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Member is not linked to your account!");
    }

    return userRepository
      .findByIdAndTypeAndDeletedAtIsNull(memberId, UserType.MEMBER)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found!"));
  }

  /**
   * Check whether an e-mail can be used to create or link a member for {@code ownerId}.
   *
   * @param email   Candidate member e-mail
   * @param ownerId Authenticated owning user UUID
   * @return Status: {@code available}, {@code already-linked}, {@code to-link}, or {@code in-use}
   */
  public StatusResponse checkEmail(String email, UUID ownerId) {
    var existingUser = userRepository.findByEmail(email);

    if (existingUser.isEmpty()) {
      return new StatusResponse("available");
    }

    Optional<UserMember> userMember = userMemberService
      .findByMemberIdAndUserId(existingUser.get().getId(), ownerId);

    if (userMember.isPresent()) {
      return new StatusResponse("already-linked");
    }

    UserType userType = existingUser.get().getType();

    if (userType == UserType.MEMBER) {
      return new StatusResponse("to-link");
    }

    return new StatusResponse("in-use");
  }

  /**
   * Create a new member user, link it to {@code owner}, and assign initial owned projects.
   *
   * @param request Member creation payload
   * @param owner   Authenticated owning user
   */
  @Transactional
  public void add(CreateMemberRequest request, User owner) {
    StatusResponse statusResponse = checkEmail(request.getEmail(), owner.getId());

    if (!statusResponse.status().equals("available")) {
      return;
    }

    User member = User.builder()
      .name(request.getName())
      .email(request.getEmail().trim().toLowerCase())
      .type(UserType.MEMBER)
      .build();

    User createdMember = userService.add(member);
    String hash = passwordService.hashPassword(request.getPassword());
    credentialService.add(hash, createdMember.getId());

    userMemberService.add(createdMember, owner);
    projectMemberService.saveAll(request.getProjectIds(), owner, createdMember);
  }

  /**
   * Update the password of a member linked to {@code ownerId}.
   *
   * @param memberId Target member UUID
   * @param password New plain-text password to hash
   * @param ownerId  Authenticated owning user UUID
   */
  @Transactional
  public void updatePassword(UUID memberId, String password, UUID ownerId) {
    getLinkedMember(memberId, ownerId);
    String hash = passwordService.hashPassword(password);
    credentialService.updatePassword(memberId, hash);
  }

  /**
   * Soft-delete a member linked to {@code ownerId}.
   *
   * @param memberId Target member UUID
   * @param ownerId  Authenticated owning user UUID
   */
  @Transactional
  public void delete(UUID memberId, UUID ownerId) {
    User member = getLinkedMember(memberId, ownerId);
    member.setDeletedAt(Instant.now());
    member.setEmail(UUID.randomUUID() + "@deleted.internal");

    Credential credential = credentialService.getByUserId(memberId);

    if (credential == null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Credential not found!");
    }

    credentialService.delete(credential.getId());
    userService.save(member);
  }
}
