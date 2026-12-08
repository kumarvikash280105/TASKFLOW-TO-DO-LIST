package com.taskflow.repository;

import com.taskflow.entity.TeamFile;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamFileRepository extends JpaRepository<TeamFile, Long> {

    List<TeamFile> findByTeamIdOrderByCreatedAtDesc(Long teamId);

    Optional<TeamFile> findByIdAndTeamId(Long id, Long teamId);
}
