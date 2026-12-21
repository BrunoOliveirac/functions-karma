package com.crm.karma.services;

import com.crm.karma.exceptions.ResourceNotFoundException;
import com.crm.karma.repositories.ClientRepository;
import com.crm.karma.repositories.NotificationRepository;
import com.crm.karma.repositories.ProjectRepository;
import com.crm.karma.repositories.SectorRepository;
import com.crm.karma.requests.UpsertSectorRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResourceOwnershipTest {

  @Mock
  private ClientRepository clientRepository;

  @Mock
  private ProjectRepository projectRepository;

  @Mock
  private SectorRepository sectorRepository;

  @Mock
  private NotificationRepository notificationRepository;

  @Mock
  private NotificationSseHub notificationSseHub;

  private SectorService sectorService;
  private ClientService clientService;
  private ProjectService projectService;
  private NotificationService notificationService;

  @BeforeEach
  void setUp() {
    sectorService = new SectorService(sectorRepository);
    clientService = new ClientService(sectorService, clientRepository);
    projectService = new ProjectService(projectRepository, clientService);
    notificationService = new NotificationService(notificationRepository, notificationSseHub);
  }

  @Test
  void clientDeleteReturnsNotFoundForForeignClient() {
    UUID attackerId = UUID.randomUUID();
    UUID foreignClientId = UUID.randomUUID();

    when(clientRepository.findByIdAndUserIdAndDeletedAtIsNull(foreignClientId, attackerId))
      .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> clientService.delete(foreignClientId, attackerId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    verify(clientRepository, never()).save(any());
  }

  @Test
  void projectToggleActiveReturnsNotFoundForForeignProject() {
    UUID attackerId = UUID.randomUUID();
    UUID foreignProjectId = UUID.randomUUID();

    when(projectRepository.findByIdAndUserIdAndDeletedAtIsNull(foreignProjectId, attackerId))
      .thenReturn(Optional.empty());

    ResourceNotFoundException exception = assertThrows(
      ResourceNotFoundException.class,
      () -> projectService.toggleActive(foreignProjectId, attackerId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    verify(projectRepository, never()).save(any());
  }

  @Test
  void sectorSaveReturnsNotFoundWhenUpdatingForeignSector() {
    UUID attackerId = UUID.randomUUID();
    UUID foreignSectorId = UUID.randomUUID();
    UpsertSectorRequest payload = new UpsertSectorRequest(foreignSectorId, "Hijacked", null);

    when(sectorRepository.findByIdAndUserIdAndDeletedAtIsNull(foreignSectorId, attackerId))
      .thenReturn(Optional.empty());

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> sectorService.save(payload, attackerId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    verify(sectorRepository, never()).save(any());
  }

  @Test
  void notificationMarkAsReadReturnsNotFoundForForeignNotification() {
    UUID attackerId = UUID.randomUUID();
    UUID foreignNotificationId = UUID.randomUUID();

    when(notificationRepository.findByIdAndUserIdAndDeletedAtIsNull(foreignNotificationId, attackerId))
      .thenReturn(Optional.empty());

    ResourceNotFoundException exception = assertThrows(
      ResourceNotFoundException.class,
      () -> notificationService.markNotificationAsRead(foreignNotificationId, attackerId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    verify(notificationRepository, never()).save(any());
  }

  @Test
  void notificationMarkAllAsReadDelegatesToBulkUpdateQuery() {
    UUID userId = UUID.randomUUID();

    assertDoesNotThrow(() -> notificationService.markAllNotificationAsRead(userId));
    verify(notificationRepository).markAllAsReadByUserId(eq(userId), any(Instant.class));
    verify(notificationRepository, never()).saveAll(any());
  }

  @Test
  void notificationDeleteReturnsNotFoundForForeignNotification() {
    UUID attackerId = UUID.randomUUID();
    UUID foreignNotificationId = UUID.randomUUID();

    when(notificationRepository.findByIdAndUserIdAndDeletedAtIsNull(foreignNotificationId, attackerId))
      .thenReturn(Optional.empty());

    ResourceNotFoundException exception = assertThrows(
      ResourceNotFoundException.class,
      () -> notificationService.delete(foreignNotificationId, attackerId)
    );

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    verify(notificationRepository, never()).save(any());
  }
}

