package com.crm.karma.services;

import com.crm.karma.exceptions.BusinessRuleException;
import com.crm.karma.exceptions.ResourceNotFoundException;
import com.crm.karma.models.Client;
import com.crm.karma.models.Project;
import com.crm.karma.repositories.ProjectRepository;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.requests.UpsertProjectRequest;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for project management scoped strictly to the owning user.
 */
@Service
@Transactional(readOnly = true)
public class ProjectService {

  private final ClientService clientService;
  private final ProjectRepository projectRepository;

  public ProjectService(ProjectRepository projectRepository, ClientService clientService) {
    this.projectRepository = projectRepository;
    this.clientService = clientService;
  }

  /**
   * List paginated non-deleted projects owned by the given user.
   *
   * @param ownerId  Authenticated user's UUID
   * @param query    Optional name search term
   * @param clientId Optional client UUID filter
   * @param pageable Pagination information
   * @return Page of matching projects ordered by name
   */
  public Page<@NonNull Project> getAllPaginated(
    UUID ownerId,
    String query,
    UUID clientId,
    Pageable pageable
  ) {
    return projectRepository.searchByUserId(
      ownerId,
      PaginatedQueryRequest.normalizeQuery(query),
      clientId,
      pageable
    );
  }

  /**
   * List all non-deleted projects owned by the given user.
   *
   * @param ownerId Authenticated user's UUID
   * @return List of projects ordered by name
   */
  public List<Project> getAll(UUID ownerId) {
    return projectRepository.findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(ownerId);
  }

  /**
   * List all active non-deleted projects owned by the given user.
   *
   * @param ownerId Authenticated user's UUID
   * @return List of active projects ordered by name
   */
  public List<Project> getAllActive(UUID ownerId) {
    return projectRepository.findAllByUserIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(ownerId);
  }

  /**
   * Find non-deleted projects matching the provided IDs that belong to the given user.
   *
   * @param projectIds Requested project UUIDs
   * @param ownerId    Authenticated user's UUID
   * @return Matching owned projects
   */
  public List<Project> getByIds(List<UUID> projectIds, UUID ownerId) {
    if (projectIds == null || projectIds.isEmpty()) {
      return List.of();
    }

    return projectRepository.findAllByIdInAndUserIdAndDeletedAtIsNull(projectIds, ownerId);
  }

  /**
   * Find a single non-deleted project owned by the given user.
   *
   * @param projectId Project UUID
   * @param ownerId   Authenticated user's UUID
   * @return The owned project
   * @throws ResourceNotFoundException 404 Not Found when the project does not exist or belongs to another user
   */
  public Project getById(UUID projectId, UUID ownerId) {
    return projectRepository.findByIdAndUserIdAndDeletedAtIsNull(projectId, ownerId)
      .orElseThrow(() -> new ResourceNotFoundException("Project not found!"));
  }

  /**
   * Create or update a project belonging to the authenticated user.
   *
   * @param upsertProject Project payload
   * @param ownerId       Authenticated user's UUID
   * @return Saved project UUID
   * @throws BusinessRuleException     400 Bad Request if clientId is missing
   * @throws ResourceNotFoundException 404 Not Found if project is not owned
   */
  @Transactional
  public UUID save(UpsertProjectRequest upsertProject, UUID ownerId) {
    if (upsertProject.getClientId() == null) {
      throw new BusinessRuleException("Client ID is required!");
    }

    Project project = upsertProject.getId() != null
      ? getById(upsertProject.getId(), ownerId)
      : new Project();

    Client client = clientService.getById(upsertProject.getClientId(), ownerId);

    project.setName(upsertProject.getName());
    project.setUserId(ownerId);
    project.setClient(client);

    Project newProject = projectRepository.save(project);
    return newProject.getId();
  }

  /**
   * Toggle the active status of a project owned by the authenticated user.
   *
   * @param projectId Project UUID
   * @param ownerId   Authenticated user's UUID
   */
  @Transactional
  public void toggleActive(UUID projectId, UUID ownerId) {
    Project project = getById(projectId, ownerId);
    project.toggleStatus();
    projectRepository.save(project);
  }

  /**
   * Soft-delete a project owned by the authenticated user.
   *
   * @param projectId Project UUID
   * @param ownerId   Authenticated user's UUID
   */
  @Transactional
  public void delete(UUID projectId, UUID ownerId) {
    Project project = getById(projectId, ownerId);
    project.setDeletedAt(Instant.now());
    projectRepository.save(project);
  }
}
