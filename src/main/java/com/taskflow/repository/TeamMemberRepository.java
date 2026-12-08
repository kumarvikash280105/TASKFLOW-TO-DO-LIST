package com.taskflow.repository;

import com.taskflow.entity.TeamMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

    boolean existsByTeamIdAndUserId(Long teamId, Long userId);

    Optional<TeamMember> findByTeamIdAndUserId(Long teamId, Long userId);

    List<TeamMember> findByTeamIdOrderByJoinedAtAsc(Long teamId);

    @Query("SELECT m FROM TeamMember m JOIN FETCH m.team WHERE m.user.id = :userId ORDER BY m.joinedAt DESC")
    List<TeamMember> findMembershipsWithTeamByUserId(@Param("userId") Long userId);
}
