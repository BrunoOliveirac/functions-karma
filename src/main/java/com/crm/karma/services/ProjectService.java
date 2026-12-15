package com.crm.karma.services;

import com.crm.karma.models.Client;
import com.crm.karma.models.Project;
import com.crm.karma.repositories.ProjectRepository;
import com.crm.karma.requests.UpsertProjectRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for project management scoped strictly to the owning user.
 */
@Service
public class ProjectService {

  private final ClientService clientService;
  private final ProjectRepository projectRepository;

  public ProjectService(ProjectRepository projectRepository, ClientService clientService) {
    this.projectRepository = projectRepository;
    this.clientService = clientService;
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
   * @throws ResponseStatusException 404 Not Found when the project does not exist or belongs to another user
   */
  public Project getById(UUID projectId, UUID ownerId) {
    return projectRepository.findByIdAndUserIdAndDeletedAtIsNull(projectId, ownerId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found!"));
  }

  /**
   * Create or update a project belonging to the authenticated user.
   *
   * @param upsertProject Project payload
   * @param ownerId       Authenticated user's UUID
   * @return Saved project UUID
   * @throws ResponseStatusException 400 Bad Request if clientId is missing, or 404 Not Found if project/client is not owned
   */
  public UUID save(UpsertProjectRequest upsertProject, UUID ownerId) {
    if (upsertProject.getClientId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client ID is required!");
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
  public void delete(UUID projectId, UUID ownerId) {
    Project project = getById(projectId, ownerId);
    project.setDeletedAt(Instant.now());
    projectRepository.save(project);
  }
}
