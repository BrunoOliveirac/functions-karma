package com.crm.karma.repositories;

import com.crm.karma.models.ProjectMember;
import lombok.NonNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProjectMemberRepository extends JpaRepository<
  @NonNull ProjectMember,
  @NonNull UUID
  > {

  @Query(
    "SELECT pm.project.id FROM ProjectMember pm " +
    "WHERE pm.member.id = :memberId AND pm.user.id = :userId"
  )
  List<UUID> findProjectIdsByMemberIdAndUserId(
    @Param("memberId") UUID memberId,
    @Param("userId") UUID userId
  );

  @Modifying
  @Query(
    "DELETE FROM ProjectMember pm " +
    "WHERE pm.member.id = :memberId AND pm.user.id = :userId AND pm.project.id IN :projectIds"
  )
  void deleteByMemberIdAndUserIdAndProjectIdIn(
    @Param("memberId") UUID memberId,
    @Param("userId") UUID userId,
    @Param("projectIds") List<UUID> projectIds
  );
}
