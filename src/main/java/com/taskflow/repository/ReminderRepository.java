package com.taskflow.repository;

import com.taskflow.entity.Reminder;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {

    List<Reminder> findByUserIdOrderByRemindAtAsc(Long userId);

    List<Reminder> findByTaskIdAndUserIdOrderByRemindAtAsc(Long taskId, Long userId);

    Optional<Reminder> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT r FROM Reminder r JOIN FETCH r.task t JOIN FETCH r.user u "
         + "WHERE r.sent = false AND r.remindAt <= :now")
    List<Reminder> findDuePendingReminders(@Param("now") LocalDateTime now);

    void deleteByTaskIdAndSentFalse(Long taskId);
}
