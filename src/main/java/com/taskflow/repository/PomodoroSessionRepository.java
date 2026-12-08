package com.taskflow.repository;

import com.taskflow.entity.PomodoroSession;
import com.taskflow.entity.enums.PomodoroSessionType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PomodoroSessionRepository extends JpaRepository<PomodoroSession, Long> {

    @Modifying
    @Query("UPDATE PomodoroSession p SET p.task = null WHERE p.task.id = :taskId")
    int detachTask(@Param("taskId") Long taskId);

    List<PomodoroSession> findTop20ByUserIdAndSessionTypeNotOrderByStartedAtDesc(Long userId, PomodoroSessionType excludedType);

    List<PomodoroSession> findTop20ByUserIdAndSessionTypeOrderByStartedAtDesc(Long userId, PomodoroSessionType sessionType);

    Optional<PomodoroSession> findByIdAndUserId(Long id, Long userId);

    void deleteByUserIdAndSessionTypeNot(Long userId, PomodoroSessionType excludedType);

    void deleteByUserIdAndSessionType(Long userId, PomodoroSessionType sessionType);

    long countByUserIdAndSessionTypeAndCompletedTrue(Long userId, PomodoroSessionType sessionType);

    @Query("SELECT COALESCE(SUM(p.durationMinutes), 0) FROM PomodoroSession p "
         + "WHERE p.user.id = :userId AND p.sessionType = :type AND p.completed = true "
         + "AND p.startedAt >= :since")
    long sumFocusMinutesSince(
        @Param("userId") Long userId,
        @Param("type") PomodoroSessionType type,
        @Param("since") LocalDateTime since
    );

    @Query("SELECT COALESCE(SUM(COALESCE(p.elapsedSeconds, p.durationMinutes * 60)), 0) FROM PomodoroSession p "
         + "WHERE p.user.id = :userId AND p.sessionType = :type AND p.completed = true "
         + "AND p.startedAt >= :since")
    long sumElapsedSecondsSince(
        @Param("userId") Long userId,
        @Param("type") PomodoroSessionType type,
        @Param("since") LocalDateTime since
    );
}
