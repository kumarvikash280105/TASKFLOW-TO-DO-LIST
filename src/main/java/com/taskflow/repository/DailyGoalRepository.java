package com.taskflow.repository;

import com.taskflow.entity.DailyGoal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyGoalRepository extends JpaRepository<DailyGoal, Long> {

    Optional<DailyGoal> findByUserIdAndGoalDate(Long userId, LocalDate goalDate);

    List<DailyGoal> findByUserIdOrderByGoalDateDesc(Long userId);

    List<DailyGoal> findTop30ByUserIdOrderByGoalDateDesc(Long userId);
}
