package com.taskflow.repository;

import com.taskflow.entity.ActivityLog;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    List<ActivityLog> findTop15ByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<ActivityLog> findByIdAndUserId(Long id, Long userId);

    void deleteByUserId(Long userId);
}
