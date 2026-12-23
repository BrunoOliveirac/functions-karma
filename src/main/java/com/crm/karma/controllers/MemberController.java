package com.crm.karma.controllers;

import com.crm.karma.enums.UserType;
import com.crm.karma.exceptions.ResourceNotFoundException;
import com.crm.karma.models.User;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.requests.*;
import com.crm.karma.responses.PaginatedResponse;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.responses.UserResponse;
import com.crm.karma.services.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/members")
@PreAuthorize("hasRole('USER')")
@Tag(name = "Members")
public class MemberController {

  private final UserRepository userRepository;
  private final MemberService memberService;
  private final UserMemberService userMemberService;
  private final NotificationService notificationService;
  private final ProjectMemberService projectMemberService;
  private final AuthenticatedUserService authenticatedUserService;

  public MemberController(
    MemberService memberService,
    UserRepository userRepository,
    UserMemberService userMemberService,
    NotificationService notificationService,
    ProjectMemberService projectMemberService,
    AuthenticatedUserService authenticatedUserService
  ) {
    this.memberService = memberService;
    this.userRepository = userRepository;
    this.userMemberService = userMemberService;
    this.notificationService = notificationService;
    this.projectMemberService = projectMemberService;
    this.authenticatedUserService = authenticatedUserService;
  }

  /**
   * List members linked to the authenticated user with pagination and optional search.
   *
   * @param authentication        Spring Security authentication
   * @param paginatedQueryRequest Object with page and query
   * @return An object with totalPages and the linked members
   */
  @Operation(summary = "List members linked to the authenticated user")
  @GetMapping("/list")
  public PaginatedResponse<UserResponse> listLinkedMembers(
    Authentication authentication,
    PaginatedQueryRequest paginatedQueryRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    Pageable pageable = PageRequest.of(paginatedQueryRequest.page() - 1, 10);

    Page<@NonNull User> paginatedMembers = userMemberService.getAllLinkedMembers(
      paginatedQueryRequest.query(),
      ownerId,
      pageable
    );

    List<UserResponse> content = paginatedMembers.getContent().stream()
      .map(UserResponse::from)
      .toList();

    return new PaginatedResponse<>(content, paginatedMembers.getTotalPages());
  }

  /**
   * List every member linked to the authenticated user, without pagination.
   *
   * @param authentication Spring Security authentication
   * @return Linked members, or an empty list
   */
  @Operation(summary = "List every member linked to the authenticated user")
  @GetMapping("/list-all")
  public List<UserResponse> listAllLinkedMembers(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return userMemberService.listAllLinkedMembers(ownerId).stream()
      .map(UserResponse::from)
      .toList();
  }

  /**
   * List the linked members selected by ID for the authenticated user.
   *
   * @param authentication  Spring Security authentication
   * @param getByIdsRequest Selected member IDs
   * @return Matching linked members
   */
  @Operation(summary = "List linked members by id")
  @PostMapping("/list-by-ids")
  public List<UserResponse> listLinkedMembersByIds(
    Authentication authentication,
    @Valid @RequestBody GetByIdsRequest getByIdsRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return userMemberService.listLinkedMembersByIds(ownerId, getByIdsRequest.getIds()).stream()
      .map(UserResponse::from)
      .toList();
  }

  /**
   * Get all project IDs owned by the authenticated user that are linked to a member.
   *
   * @param authentication Spring Security authentication
   * @param memberId       Linked member ID
   * @return List of owned project IDs assigned to the member
   */
  @Operation(summary = "Get all project IDs linked to a member")
  @GetMapping("/projects/{memberId}")
  public List<UUID> getLinkedProjectIds(
    Authentication authentication,
    @PathVariable UUID memberId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return projectMemberService.findByMemberId(memberId, ownerId);
  }

  /**
   * Create a member user and link it to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param request        The member data to be created
   */
  @Operation(summary = "Create a member user")
  @PostMapping("/create")
  public void createMember(
    Authentication authentication,
    @Valid @RequestBody CreateMemberRequest request
  ) {
    User owner = authenticatedUserService.requireUser(authentication);
    memberService.add(request, owner);
  }

  /**
   * Synchronize project assignments for a member linked to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param memberId       Linked member ID
   * @param request        Selected and initial project IDs
   * @return Success status
   */
  @Operation(summary = "Manage projects assigned to a linked member")
  @PostMapping("/management-projects/{memberId}")
  public StatusResponse managementProjectMembers(
    Authentication authentication,
    @PathVariable UUID memberId,
    @Valid @RequestBody ManagementProjectMembersRequest request
  ) {
    User owner = authenticatedUserService.requireUser(authentication);

    projectMemberService.managementProjectMembers(
      memberId,
      owner,
      request.getProjectIds(),
      request.getInitialProjectIds()
    );

    return new StatusResponse("success");
  }

  /**
   * Link an existing member account with the authenticated user.
   *
   * @param authentication    Spring Security authentication
   * @param linkMemberRequest Member's e-mail
   * @return Success status
   */
  @Operation(summary = "Link a member with the authenticated user")
  @PostMapping("/link")
  public StatusResponse linkMember(
    Authentication authentication,
    @Valid @RequestBody LinkMemberRequest linkMemberRequest
  ) {
    User owner = authenticatedUserService.requireUser(authentication);

    User member = userRepository
      .findByEmailAndTypeAndDeletedAtIsNull(linkMemberRequest.getEmail(), UserType.MEMBER)
      .orElseThrow(() -> new ResourceNotFoundException("Member not found!"));

    userMemberService.add(member, owner);

    notificationService.add(
      "linked_by_user",
      "user",
      owner,
      member,
      owner.getId(),
      owner.getName()
    );

    return new StatusResponse("success");
  }

  /**
   * Unlink a member from the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param request        Member ID to unlink
   * @return Success status
   */
  @Operation(summary = "Unlink a member from the authenticated user")
  @DeleteMapping("/unlink")
  public StatusResponse unlinkMember(
    Authentication authentication,
    @Valid @RequestBody UnlinkMemberRequest request
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    userMemberService.unlink(request.getMemberId(), ownerId);
    return new StatusResponse("success");
  }

  /**
   * Verify if an e-mail is available to create or link a member for the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param request        Object with e-mail
   * @return Availability status
   */
  @Operation(summary = "Verify the availability of an e-mail address")
  @PostMapping("/check-email")
  public StatusResponse checkEmail(
    Authentication authentication,
    @Valid @RequestBody CheckMemberEmailRequest request
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return memberService.checkEmail(request.getEmail(), ownerId);
  }

  /**
   * Update the password of a member linked to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param memberId       Linked member ID
   * @param request        Object with the new password
   * @return OK status when update succeeds
   */
  @Operation(summary = "Update a linked member user's password")
  @PatchMapping("/update-password/{memberId}")
  public StatusResponse updatePassword(
    Authentication authentication,
    @PathVariable UUID memberId,
    @Valid @RequestBody UpdateMemberPasswordRequest request
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    memberService.updatePassword(memberId, request.getPassword(), ownerId);
    return new StatusResponse("OK");
  }

  /**
   * Soft delete a member linked to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param memberId       Linked member ID to delete
   * @return OK status when deletion succeeds
   */
  @Operation(summary = "Delete logically a linked member user")
  @DeleteMapping("/delete/{memberId}")
  public StatusResponse deleteMember(
    Authentication authentication,
    @PathVariable UUID memberId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    memberService.delete(memberId, ownerId);
    return new StatusResponse("OK");
  }
}
