package com.taskflow.repository;

import com.taskflow.entity.Subtask;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubtaskRepository extends JpaRepository<Subtask, Long> {

    List<Subtask> findByTaskIdOrderBySortOrderAscIdAsc(Long taskId);

    Optional<Subtask> findByIdAndTaskIdAndTaskUserId(Long id, Long taskId, Long userId);

    long countByTaskId(Long taskId);

    long countByTaskIdAndCompletedTrue(Long taskId);
}
