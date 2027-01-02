package com.crm.karma.services;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.Client;
import com.crm.karma.models.Notification;
import com.crm.karma.models.Project;
import com.crm.karma.models.Sector;
import com.crm.karma.models.User;
import com.crm.karma.repositories.ClientRepository;
import com.crm.karma.repositories.NotificationRepository;
import com.crm.karma.repositories.ProjectRepository;
import com.crm.karma.repositories.SectorRepository;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.responses.NotificationCounts;
import com.crm.karma.responses.NotificationListResponse;
import com.crm.karma.utils.CursorCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaginationServiceTest {

  @Mock
  private ProjectRepository projectRepository;
  @Mock
  private ClientRepository clientRepository;
  @Mock
  private SectorRepository sectorRepository;
  @Mock
  private UserRepository userRepository;
  @Mock
  private UserService userService;
  @Mock
  private PasswordService passwordService;
  @Mock
  private CredentialService credentialService;
  @Mock
  private NotificationRepository notificationRepository;
  @Mock
  private NotificationSseHub notificationSseHub;

  @Test
  void paginatedQueryRequestClampsInvalidPageAndSize() {
    Pageable low = PaginatedQueryRequest.toPageable(0, 0);
    assertEquals(0, low.getPageNumber());
    assertEquals(10, low.getPageSize());

    Pageable high = PaginatedQueryRequest.toPageable(3, 500);
    assertEquals(2, high.getPageNumber());
    assertEquals(100, high.getPageSize());

    assertEquals("", PaginatedQueryRequest.normalizeQuery(null));
    assertEquals("abc", PaginatedQueryRequest.normalizeQuery("  abc  "));
  }

  @Test
  void projectServiceDelegatesPaginatedSearchWithNormalizedQuery() {
    SectorService sectorService = new SectorService(sectorRepository);
    ClientService clientService = new ClientService(sectorService, clientRepository);
    ProjectService projectService = new ProjectService(projectRepository, clientService);

    UUID ownerId = UUID.randomUUID();
    UUID clientId = UUID.randomUUID();
    Pageable pageable = PageRequest.of(0, 10);
    Page<Project> expected = new PageImpl<>(List.of());

    when(projectRepository.searchByUserId(ownerId, "alpha", clientId, pageable))
      .thenReturn(expected);

    Page<Project> result = projectService.getAllPaginated(ownerId, "  alpha ", clientId, pageable);

    assertSame(expected, result);
    verify(projectRepository).searchByUserId(ownerId, "alpha", clientId, pageable);
  }

  @Test
  void clientServiceDelegatesPaginatedSearchWithFavoriteFilter() {
    SectorService sectorService = new SectorService(sectorRepository);
    ClientService clientService = new ClientService(sectorService, clientRepository);

    UUID ownerId = UUID.randomUUID();
    Pageable pageable = PageRequest.of(1, 10);
    Page<Client> expected = new PageImpl<>(List.of());

    when(clientRepository.searchByUserId(ownerId, "acme", true, pageable))
      .thenReturn(expected);

    Page<Client> result = clientService.getAllPaginated(ownerId, " acme ", true, pageable);

    assertSame(expected, result);
    verify(clientRepository).searchByUserId(ownerId, "acme", true, pageable);
  }

  @Test
  void sectorAndSupportServicesDelegatePaginatedSearch() {
    SectorService sectorService = new SectorService(sectorRepository);
    SupportService supportService = new SupportService(
      userRepository,
      userService,
      passwordService,
      credentialService
    );

    UUID ownerId = UUID.randomUUID();
    Pageable pageable = PageRequest.of(0, 10);

    when(sectorRepository.searchByUserId(ownerId, "tech", pageable))
      .thenReturn(new PageImpl<Sector>(List.of()));
    when(userRepository.searchByType(UserType.SUPPORT, "ana", pageable))
      .thenReturn(new PageImpl<User>(List.of()));

    sectorService.getAllPaginated(ownerId, "tech", pageable);
    supportService.getAllPaginated("ana", pageable);

    verify(sectorRepository).searchByUserId(ownerId, "tech", pageable);
    verify(userRepository).searchByType(UserType.SUPPORT, "ana", pageable);
  }

  @Test
  void notificationServiceUsesCursorKeysetPagination() {
    NotificationService notificationService = new NotificationService(
      notificationRepository,
      notificationSseHub
    );

    UUID userId = UUID.randomUUID();
    User user = User.builder().id(userId).name("User").email("u@test.com").type(UserType.USER).build();

    Instant t3 = Instant.parse("2026-12-30T10:03:00Z");
    Instant t2 = Instant.parse("2026-12-30T10:02:00Z");
    Instant t1 = Instant.parse("2026-12-30T10:01:00Z");

    Notification n3 = Notification.builder().id(UUID.randomUUID()).user(user).code("c").type("t").createdAt(t3).build();
    Notification n2 = Notification.builder().id(UUID.randomUUID()).user(user).code("c").type("t").createdAt(t2).build();
    Notification n1 = Notification.builder().id(UUID.randomUUID()).user(user).code("c").type("t").createdAt(t1).build();

    when(notificationRepository.findLatestByUserId(eq(userId), eq(""), eq("all"), eq(PageRequest.of(0, 3))))
      .thenReturn(List.of(n3, n2, n1));
    when(notificationRepository.countByUserIdAndQuery(userId, ""))
      .thenReturn(new NotificationCounts(3, 3, 0));

    NotificationListResponse firstSlice = notificationService.list(userId, null, 2, "", "all");

    assertEquals(2, firstSlice.notifications().size());
    assertTrue(firstSlice.hasMore());
    assertEquals(CursorCodec.encode(t2, n2.getId()), firstSlice.nextCursor());

    when(notificationRepository.findOlderByUserId(
      eq(userId), eq(""), eq("all"), eq(t2), eq(n2.getId()), eq(PageRequest.of(0, 3))
    )).thenReturn(List.of(n1));

    NotificationListResponse secondSlice = notificationService.list(
      userId,
      firstSlice.nextCursor(),
      2,
      "",
      "all"
    );

    assertEquals(1, secondSlice.notifications().size());
    assertFalse(secondSlice.hasMore());
    assertNull(secondSlice.nextCursor());
  }
}

