package com.taskflow.repository;

import com.taskflow.entity.HabitLog;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HabitLogRepository extends JpaRepository<HabitLog, Long> {

    Optional<HabitLog> findByHabitIdAndLogDate(Long habitId, LocalDate logDate);

    List<HabitLog> findByHabitIdAndCompletedTrueOrderByLogDateAsc(Long habitId);

    List<HabitLog> findByUserIdAndLogDateBetweenAndCompletedTrue(Long userId, LocalDate startDate, LocalDate endDate);

    long countByUserIdAndCompletedTrue(Long userId);
}
