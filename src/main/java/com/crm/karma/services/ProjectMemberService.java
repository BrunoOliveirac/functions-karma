package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.*;
import com.crm.karma.repositories.ProjectMemberRepository;
import com.crm.karma.repositories.ProjectRepository;
import com.crm.karma.repositories.UserMemberRepository;
import com.crm.karma.repositories.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

/**
 * Manages project assignments between an owning {@link User} and their linked {@link UserType#MEMBER} users.
 */
@Service
@Transactional(readOnly = true)
public class ProjectMemberService {

  private final UserRepository userRepository;
  private final ProjectRepository projectRepository;
  private final NotificationService notificationService;
  private final UserMemberRepository userMemberRepository;
  private final ProjectMemberRepository projectMemberRepository;

  public ProjectMemberService(
    UserRepository userRepository,
    ProjectRepository projectRepository,
    NotificationService notificationService,
    UserMemberRepository userMemberRepository,
    ProjectMemberRepository projectMemberRepository
  ) {
    this.userRepository = userRepository;
    this.projectRepository = projectRepository;
    this.notificationService = notificationService;
    this.userMemberRepository = userMemberRepository;
    this.projectMemberRepository = projectMemberRepository;
  }

  /**
   * List project IDs owned by {@code ownerId} that are assigned to {@code memberId}.
   *
   * @param memberId Linked member UUID
   * @param ownerId  Authenticated owning user UUID
   * @return Assigned project UUIDs belonging to {@code ownerId}
   * @throws ResponseStatusException 403 Forbidden if the member is not linked to {@code ownerId}
   */
  public List<UUID> findByMemberId(UUID memberId, UUID ownerId) {
    requireLinkedMember(memberId, ownerId);
    return projectMemberRepository.findProjectIdsByMemberIdAndUserId(memberId, ownerId);
  }

  /**
   * Assign owned projects to a linked member and notify the member.
   *
   * @param projectIds Project UUIDs to assign (must all belong to {@code owner})
   * @param owner      Authenticated owning user
   * @param member     Target member user
   * @throws ResponseStatusException 403 Forbidden if any project does not belong to {@code owner}
   */
  @Transactional
  public void saveAll(List<UUID> projectIds, User owner, User member) {
    if (projectIds == null || projectIds.isEmpty()) {
      return;
    }

    List<UUID> distinctProjectIds = projectIds.stream().distinct().toList();
    List<Project> projects = projectRepository.findAllByIdInAndUserIdAndDeletedAtIsNull(
      distinctProjectIds,
      owner.getId()
    );

    if (projects.size() != distinctProjectIds.size()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "One or more projects do not belong to you!");
    }

    List<ProjectMember> projectMembers = new ArrayList<>();
    List<Notification> notifications = new ArrayList<>();

    for (Project project : projects) {
      projectMembers.add(
        ProjectMember.builder()
          .user(owner)
          .member(member)
          .project(project)
          .build()
      );

      notifications.add(
        Notification.builder()
          .code("linked_to_project")
          .type("project")
          .referenceLabel(project.getName())
          .referenceId(project.getId())
          .actor(owner)
          .user(member)
          .build()
      );
    }

    notificationService.saveAll(notifications);
    projectMemberRepository.saveAll(projectMembers);
  }

  /**
   * Synchronize a linked member's project assignments for the authenticated owning user.
   *
   * @param memberId          Linked member UUID
   * @param owner             Authenticated owning user
   * @param projectIds        Currently selected project UUIDs
   * @param initialProjectIds Previously selected project UUIDs
   * @throws ResponseStatusException 403 Forbidden if member is not linked or projects are not owned
   */
  @Transactional
  public void managementProjectMembers(
    UUID memberId,
    User owner,
    List<UUID> projectIds,
    List<UUID> initialProjectIds
  ) {
    requireLinkedMember(memberId, owner.getId());

    Set<UUID> selectedProjectIds = new HashSet<>(projectIds != null ? projectIds : List.of());
    Set<UUID> initialIds = new HashSet<>(initialProjectIds != null ? initialProjectIds : List.of());

    List<UUID> projectIdsToCreate = selectedProjectIds.stream()
      .filter(id -> !initialIds.contains(id))
      .toList();

    List<UUID> projectIdsToDelete = initialIds.stream()
      .filter(id -> !selectedProjectIds.contains(id))
      .toList();

    if (!projectIdsToDelete.isEmpty()) {
      projectMemberRepository.deleteByMemberIdAndUserIdAndProjectIdIn(
        memberId,
        owner.getId(),
        projectIdsToDelete
      );
    }

    if (!projectIdsToCreate.isEmpty()) {
      User member = userRepository
        .findByIdAndTypeAndDeletedAtIsNull(memberId, UserType.MEMBER)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found!"));

      saveAll(projectIdsToCreate, owner, member);
    }
  }

  private void requireLinkedMember(UUID memberId, UUID ownerId) {
    if (userMemberRepository.findByMemberIdAndUserId(memberId, ownerId).isEmpty()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Member is not linked to your account!");
    }
  }
}
