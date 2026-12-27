package com.crm.karma.repositories;

import com.crm.karma.models.Project;
import lombok.NonNull;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<@NonNull Project, @NonNull UUID> {

  @EntityGraph(attributePaths = {"client", "client.sector"})
  List<Project> findAllByUserIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  @EntityGraph(attributePaths = {"client", "client.sector"})
  List<Project> findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  @EntityGraph(attributePaths = {"client", "client.sector"})
  Optional<Project> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  @EntityGraph(attributePaths = {"client", "client.sector"})
  List<Project> findAllByIdInAndUserIdAndDeletedAtIsNull(List<UUID> ids, UUID userId);
}
