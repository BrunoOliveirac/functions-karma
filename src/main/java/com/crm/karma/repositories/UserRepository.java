package com.crm.karma.repositories;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.User;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<@NonNull User, @NonNull UUID> {

  @Query(
    """
      SELECT u FROM User u
      WHERE u.type = :type
        AND u.deletedAt IS NULL
        AND (
          :query = ''
          OR LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%'))
          OR LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%'))
        )
      ORDER BY u.name ASC
      """
  )
  Page<@NonNull User> searchByType(
    @Param("type") UserType type,
    @Param("query") String query,
    Pageable pageable
  );

  Optional<User> findByEmail(String email);

  Optional<User> findByEmailAndIdNot(String email, UUID id);

  List<User> findAllByTypeAndDeletedAtIsNullOrderByNameAsc(UserType type);

  Optional<User> findByIdAndTypeAndDeletedAtIsNull(UUID id, UserType type);

  Optional<User> findByEmailAndTypeAndDeletedAtIsNull(String email, UserType type);
}
