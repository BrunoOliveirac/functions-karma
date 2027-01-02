package com.crm.karma.controllers;

import com.crm.karma.requests.GetByIdsRequest;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.requests.UpsertProjectRequest;
import com.crm.karma.responses.PaginatedResponse;
import com.crm.karma.responses.ProjectResponse;
import com.crm.karma.responses.StatusResponse;
import com.crm.karma.services.AuthenticatedUserService;
import com.crm.karma.services.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/projects")
@PreAuthorize("hasAnyRole('USER', 'MEMBER')")
@Tag(name = "Projects")
public class ProjectController {

  private final ProjectService projectService;
  private final AuthenticatedUserService authenticatedUserService;

  public ProjectController(
    ProjectService projectService,
    AuthenticatedUserService authenticatedUserService
  ) {
    this.projectService = projectService;
    this.authenticatedUserService = authenticatedUserService;
  }

  /**
   * List paginated projects of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @param page           1-based page number
   * @param pageSize       Items per page
   * @param query          Optional name search term
   * @param clientId       Optional client UUID filter
   * @return A paginated project list
   */
  @Operation(summary = "List paginated projects of the authenticated account")
  @GetMapping("/list")
  public PaginatedResponse<ProjectResponse> listProjects(
    Authentication authentication,
    @RequestParam(defaultValue = "1") int page,
    @RequestParam(defaultValue = "10") int pageSize,
    @RequestParam(defaultValue = "") String query,
    @RequestParam(required = false) UUID clientId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    Pageable pageable = PaginatedQueryRequest.toPageable(page, pageSize);

    return PaginatedResponse.from(
      projectService.getAllPaginated(ownerId, query, clientId, pageable),
      ProjectResponse::from
    );
  }

  /**
   * List all projects of the authenticated user account without pagination.
   *
   * @param authentication Spring Security authentication
   * @return A project list or an empty list
   */
  @Operation(summary = "List all projects of the authenticated account")
  @GetMapping("/list-all")
  public List<ProjectResponse> listAllProjects(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return projectService.getAll(ownerId).stream()
      .map(ProjectResponse::from)
      .toList();
  }

  /**
   * List all active projects of the authenticated user account.
   *
   * @param authentication Spring Security authentication
   * @return A project list with only active items or an empty list
   */
  @Operation(summary = "List all active projects of the authenticated account")
  @GetMapping("/list-actives")
  public List<ProjectResponse> listActiveProjects(Authentication authentication) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return projectService.getAllActive(ownerId).stream()
      .map(ProjectResponse::from)
      .toList();
  }

  /**
   * Get a specific project owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param projectId      Project ID to retrieve
   * @return The owned project
   */
  @Operation(summary = "Get a specific project")
  @GetMapping("/{projectId}")
  public ProjectResponse getProject(Authentication authentication, @PathVariable UUID projectId) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return ProjectResponse.from(projectService.getById(projectId, ownerId));
  }

  /**
   * List specific projects owned by the authenticated user.
   *
   * @param authentication  Spring Security authentication
   * @param getByIdsRequest ID list
   * @return List of owned matching projects
   */
  @Operation(summary = "List specific projects")
  @PostMapping("/list-by-ids")
  public List<ProjectResponse> listByIds(
    Authentication authentication,
    @Valid @RequestBody GetByIdsRequest getByIdsRequest
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);

    return projectService.getByIds(getByIdsRequest.getIds(), ownerId).stream()
      .map(ProjectResponse::from)
      .toList();
  }

  /**
   * Create or update a project belonging to the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param project        Project payload to create or update
   * @return Project ID created or updated
   */
  @Operation(summary = "Create or edit a project")
  @PostMapping("/upsert")
  public UUID upsertProject(
    Authentication authentication,
    @Valid @RequestBody UpsertProjectRequest project
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    return projectService.save(project, ownerId);
  }

  /**
   * Toggle the active status of a project owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param projectId      Project ID
   * @return OK status when update succeeds
   */
  @Operation(summary = "Toggle active status of a specific project")
  @PatchMapping("/toggle-active/{projectId}")
  public StatusResponse toggleActiveProject(
    Authentication authentication,
    @PathVariable UUID projectId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    projectService.toggleActive(projectId, ownerId);
    return new StatusResponse("OK");
  }

  /**
   * Logically delete a project owned by the authenticated user.
   *
   * @param authentication Spring Security authentication
   * @param projectId      Project ID to delete
   * @return OK status when deletion succeeds
   */
  @Operation(summary = "Delete logically a specific project")
  @DeleteMapping("/delete/{projectId}")
  public StatusResponse deleteProject(
    Authentication authentication,
    @PathVariable UUID projectId
  ) {
    UUID ownerId = authenticatedUserService.requireUserId(authentication);
    projectService.delete(projectId, ownerId);
    return new StatusResponse("OK");
  }
}
