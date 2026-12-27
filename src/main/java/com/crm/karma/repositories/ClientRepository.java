package com.crm.karma.repositories;

import com.crm.karma.models.Client;
import lombok.NonNull;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientRepository extends JpaRepository<@NonNull Client, @NonNull UUID> {

  @EntityGraph(attributePaths = {"sector"})
  List<Client> findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  @EntityGraph(attributePaths = {"sector"})
  Optional<Client> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  @EntityGraph(attributePaths = {"sector"})
  List<Client> findAllByIdInAndUserIdAndDeletedAtIsNull(List<UUID> ids, UUID userId);

  Optional<Client> findByUserIdAndEmailAndDeletedAtIsNull(UUID userId, String email);
}
