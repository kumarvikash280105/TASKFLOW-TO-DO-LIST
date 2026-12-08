package com.taskflow.repository;

import com.taskflow.entity.TeamTask;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamTaskRepository extends JpaRepository<TeamTask, Long> {

    List<TeamTask> findByTeamIdOrderByCreatedAtDesc(Long teamId);

    Optional<TeamTask> findByIdAndTeamId(Long id, Long teamId);
}
