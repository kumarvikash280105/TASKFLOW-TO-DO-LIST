package com.taskflow.repository;

import com.taskflow.entity.Task;
import com.taskflow.entity.enums.TaskStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    Optional<Task> findByIdAndUserId(Long id, Long userId);

    List<Task> findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, TaskStatus status);

    long countByUserIdAndCategoryId(Long userId, Long categoryId);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.user.id = :userId AND t.dueDate < :today "
         + "AND t.status NOT IN :excludedStatuses")
    long countOverdueByUserId(
        @Param("userId") Long userId,
        @Param("today") LocalDate today,
        @Param("excludedStatuses") Collection<TaskStatus> excludedStatuses
    );

    @Query("SELECT t FROM Task t LEFT JOIN FETCH t.category WHERE t.user.id = :userId "
         + "AND t.dueDate = :today ORDER BY t.priority ASC, t.dueTime ASC, t.sortOrder ASC")
    List<Task> findTodayTasks(@Param("userId") Long userId, @Param("today") LocalDate today);

    @Query("SELECT t FROM Task t LEFT JOIN FETCH t.category WHERE t.user.id = :userId "
         + "AND t.dueDate > :start AND t.dueDate <= :end AND t.status NOT IN :excludedStatuses "
         + "ORDER BY t.dueDate ASC, t.dueTime ASC, t.priority ASC")
    List<Task> findUpcomingTasks(
        @Param("userId") Long userId,
        @Param("start") LocalDate start,
        @Param("end") LocalDate end,
        @Param("excludedStatuses") Collection<TaskStatus> excludedStatuses
    );

    @Query("SELECT t FROM Task t LEFT JOIN FETCH t.category WHERE t.user.id = :userId "
         + "AND t.dueDate >= :startDate AND t.dueDate <= :endDate "
         + "ORDER BY t.dueDate ASC, t.dueTime ASC, t.priority ASC")
    List<Task> findCalendarTasks(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("SELECT COUNT(t) FROM Task t WHERE t.user.id = :userId AND t.status = :status "
         + "AND t.completedAt >= :since")
    long countCompletedSince(
        @Param("userId") Long userId,
        @Param("status") TaskStatus status,
        @Param("since") LocalDateTime since
    );

    @Query("SELECT t FROM Task t WHERE t.user.id = :userId AND t.status = :status "
         + "AND t.completedAt >= :start AND t.completedAt <= :end")
    List<Task> findCompletedBetween(
        @Param("userId") Long userId,
        @Param("status") TaskStatus status,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end
    );

    @Query("SELECT t FROM Task t JOIN FETCH t.user WHERE t.dueDate < :today "
         + "AND t.status NOT IN :excludedStatuses")
    List<Task> findAllOverdueTasks(
        @Param("today") LocalDate today,
        @Param("excludedStatuses") Collection<TaskStatus> excludedStatuses
    );

    @Query("SELECT t FROM Task t JOIN FETCH t.user WHERE t.dueDate >= :today AND t.dueDate <= :horizon "
         + "AND t.status NOT IN :excludedStatuses")
    List<Task> findAllApproachingDeadlineTasks(
        @Param("today") LocalDate today,
        @Param("horizon") LocalDate horizon,
        @Param("excludedStatuses") Collection<TaskStatus> excludedStatuses
    );

    @Modifying
    @Query("UPDATE Task t SET t.category = :targetCategory WHERE t.user.id = :userId AND t.category.id = :sourceCategoryId")
    int reassignCategory(
        @Param("userId") Long userId,
        @Param("sourceCategoryId") Long sourceCategoryId,
        @Param("targetCategory") com.taskflow.entity.Category targetCategory
    );

    @Modifying
    @Query("DELETE FROM Task t WHERE t.user.id = :userId AND t.category.id = :categoryId")
    int deleteByUserIdAndCategoryId(@Param("userId") Long userId, @Param("categoryId") Long categoryId);
}
