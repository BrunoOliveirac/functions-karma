package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.User;
import com.crm.karma.models.UserMember;
import com.crm.karma.repositories.ProjectMemberRepository;
import com.crm.karma.repositories.ProjectRepository;
import com.crm.karma.repositories.UserMemberRepository;
import com.crm.karma.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberOwnershipTest {

  @Mock
  private UserService userService;

  @Mock
  private UserRepository userRepository;

  @Mock
  private PasswordService passwordService;

  @Mock
  private CredentialService credentialService;

  @Mock
  private UserMemberService userMemberService;

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private NotificationService notificationService;

  @Mock
  private UserMemberRepository userMemberRepository;

  @Mock
  private ProjectMemberRepository projectMemberRepository;

  private MemberService memberService;
  private ProjectMemberService projectMemberService;

  @BeforeEach
  void setUp() {
    projectMemberService = new ProjectMemberService(
      userRepository,
      projectRepository,
      notificationService,
      userMemberRepository,
      projectMemberRepository
    );

    memberService = new MemberService(
      userService,
      userRepository,
      passwordService,
      credentialService,
      userMemberService,
      projectMemberService
    );
  }

  @Test
  void updatePasswordRejectsUnlinkedMemberWithForbidden() {
    UUID attackerId = UUID.randomUUID();
    UUID otherTenantMemberId = UUID.randomUUID();

    when(userMemberService.findByMemberIdAndUserId(otherTenantMemberId, attackerId))
      .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> memberService.updatePassword(otherTenantMemberId, "NewPass1!", attackerId)
    );

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(credentialService, never()).updatePassword(any(), any());
  }

  @Test
  void deleteMemberRejectsUnlinkedMemberWithForbidden() {
    UUID attackerId = UUID.randomUUID();
    UUID otherTenantMemberId = UUID.randomUUID();

    when(userMemberService.findByMemberIdAndUserId(otherTenantMemberId, attackerId))
      .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> memberService.delete(otherTenantMemberId, attackerId)
    );

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(userService, never()).save(any());
  }

  @Test
  void findProjectsByMemberIdRejectsUnlinkedMemberWithForbidden() {
    UUID attackerId = UUID.randomUUID();
    UUID otherTenantMemberId = UUID.randomUUID();

    when(userMemberRepository.findByMemberIdAndUserId(otherTenantMemberId, attackerId))
      .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> projectMemberService.findByMemberId(otherTenantMemberId, attackerId)
    );

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(projectMemberRepository, never()).findProjectIdsByMemberIdAndUserId(any(), any());
  }

  @Test
  void managementProjectMembersRejectsProjectOwnedByAnotherUser() {
    User owner = User.builder().id(UUID.randomUUID()).type(UserType.USER).name("Owner").build();
    User member = User.builder().id(UUID.randomUUID()).type(UserType.MEMBER).name("Member").build();
    UUID foreignProjectId = UUID.randomUUID();

    when(userMemberRepository.findByMemberIdAndUserId(member.getId(), owner.getId()))
      .thenReturn(Optional.of(UserMember.builder().user(owner).member(member).build()));
    when(userRepository.findByIdAndTypeAndDeletedAtIsNull(member.getId(), UserType.MEMBER))
      .thenReturn(Optional.of(member));
    when(projectRepository.findAllByIdInAndUserIdAndDeletedAtIsNull(List.of(foreignProjectId), owner.getId()))
      .thenReturn(List.of());

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> projectMemberService.managementProjectMembers(
        member.getId(),
        owner,
        List.of(foreignProjectId),
        List.of()
      )
    );

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(projectMemberRepository, never()).saveAll(any());
  }
}

