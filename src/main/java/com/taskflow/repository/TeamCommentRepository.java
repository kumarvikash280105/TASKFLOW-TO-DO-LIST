package com.taskflow.repository;

import com.taskflow.entity.TeamComment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamCommentRepository extends JpaRepository<TeamComment, Long> {

    List<TeamComment> findByTeamTaskIdOrderByCreatedAtAsc(Long teamTaskId);
}
