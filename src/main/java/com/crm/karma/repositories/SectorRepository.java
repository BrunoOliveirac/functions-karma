package com.crm.karma.repositories;

import com.crm.karma.models.Sector;
import lombok.NonNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SectorRepository extends JpaRepository<@NonNull Sector, @NonNull UUID> {

  List<Sector> findAllByUserIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  List<Sector> findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(UUID userId);

  Optional<Sector> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

  List<Sector> findAllByIdInAndUserIdAndDeletedAtIsNull(List<UUID> ids, UUID userId);
}
