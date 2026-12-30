package com.crm.karma.responses;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.Client;
import com.crm.karma.models.Notification;
import com.crm.karma.models.Project;
import com.crm.karma.models.Sector;
import com.crm.karma.models.User;
import com.crm.karma.repositories.NotificationRepository;
import com.crm.karma.services.NotificationService;
import com.crm.karma.services.NotificationSseHub;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResponseMappingTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Mock
  private NotificationRepository notificationRepository;

  @Mock
  private NotificationSseHub notificationSseHub;

  @Test
  void userResponseExcludesInternalSecurityAndSoftDeleteFields() throws Exception {
    Instant now = Instant.parse("2026-12-18T12:00:00Z");

    User user = User.builder()
      .id(UUID.randomUUID())
      .name("Alice")
      .email("alice@karma.com")
      .avatar("data:image/jpeg;base64,abc")
      .type(UserType.MEMBER)
      .active(true)
      .createdAt(now)
      .updatedAt(now)
      .deletedAt(now)
      .failedLoginAttempts(4)
      .lockedUntil(now.plusSeconds(900))
      .build();

    UserResponse response = UserResponse.from(user);
    String json = objectMapper.writeValueAsString(response);

    assertEquals(user.getId(), response.id());
    assertEquals("Alice", response.name());
    assertEquals("alice@karma.com", response.email());
    assertEquals(UserType.MEMBER, response.type());
    assertFalse(json.contains("failedLoginAttempts"));
    assertFalse(json.contains("lockedUntil"));
    assertFalse(json.contains("deletedAt"));
  }

  @Test
  void projectResponseMapsNestedClientAndSectorWithoutDeletedAt() throws Exception {
    UUID ownerId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-18T12:00:00Z");

    Sector sector = Sector.builder()
      .id(UUID.randomUUID())
      .name("Finance")
      .userId(ownerId)
      .active(true)
      .createdAt(now)
      .deletedAt(now)
      .build();

    Client client = Client.builder()
      .id(UUID.randomUUID())
      .name("Acme Corp")
      .email("contact@acme.com")
      .phone("11999999999")
      .userId(ownerId)
      .budget(5000L)
      .favorite(true)
      .sector(sector)
      .active(true)
      .createdAt(now)
      .deletedAt(now)
      .build();

    Project project = Project.builder()
      .id(UUID.randomUUID())
      .name("CRM Migration")
      .userId(ownerId)
      .client(client)
      .active(true)
      .createdAt(now)
      .deletedAt(now)
      .build();

    ProjectResponse response = ProjectResponse.from(project);
    String json = objectMapper.writeValueAsString(response);

    assertEquals("CRM Migration", response.name());
    assertNotNull(response.client());
    assertEquals("Acme Corp", response.client().name());
    assertNotNull(response.client().sector());
    assertEquals("Finance", response.client().sector().name());
    assertFalse(json.contains("deletedAt"));
  }

  @Test
  void clientResponseHandlesNullSectorGracefully() {
    Client client = Client.builder()
      .id(UUID.randomUUID())
      .name("Solo Client")
      .email("solo@karma.com")
      .phone("11988888888")
      .userId(UUID.randomUUID())
      .budget(1000L)
      .favorite(false)
      .sector(null)
      .active(true)
      .build();

    ClientResponse response = ClientResponse.from(client);

    assertEquals("Solo Client", response.name());
    assertNull(response.sector());
  }

  @Test
  void notificationServiceMapsEntitiesToNotificationResponses() throws Exception {
    NotificationService notificationService = new NotificationService(
      notificationRepository,
      notificationSseHub
    );

    UUID userId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-18T12:00:00Z");

    User recipient = User.builder()
      .id(userId)
      .name("Recipient")
      .email("recipient@karma.com")
      .type(UserType.USER)
      .failedLoginAttempts(3)
      .lockedUntil(now)
      .build();

    Notification systemNotification = Notification.builder()
      .id(UUID.randomUUID())
      .code("ticket_accepted")
      .type("ticket")
      .referenceId(UUID.randomUUID())
      .referenceLabel("Ticket #42")
      .readAt(null)
      .user(recipient)
      .actor(null)
      .active(true)
      .createdAt(now)
      .deletedAt(now)
      .build();

    when(
      notificationRepository.findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
        eq(userId),
        any(Pageable.class)
      )
    ).thenReturn(List.of(systemNotification));

    LatestNotificationsResponse latest = notificationService.listLatest(userId);
    assertEquals(1, latest.notifications().size());
    assertTrue(latest.hasUnreadNotifications());
    assertNull(latest.notifications().getFirst().actor());
    assertEquals("Recipient", latest.notifications().getFirst().user().name());

    String latestJson = objectMapper.writeValueAsString(latest);
    assertFalse(latestJson.contains("failedLoginAttempts"));
    assertFalse(latestJson.contains("lockedUntil"));
    assertFalse(latestJson.contains("deletedAt"));

    when(
      notificationRepository.findLatestByUserId(eq(userId), eq(""), eq("all"), any(Pageable.class))
    ).thenReturn(List.of(systemNotification));
    when(notificationRepository.countByUserIdAndQuery(userId, ""))
      .thenReturn(new NotificationCounts(1, 1, 0));

    NotificationListResponse list = notificationService.list(userId, null, 10, "", "all");
    assertEquals(1, list.notifications().size());
    assertFalse(list.hasMore());
    assertNull(list.nextCursor());
    assertEquals("Ticket #42", list.notifications().getFirst().referenceLabel());
  }
}

