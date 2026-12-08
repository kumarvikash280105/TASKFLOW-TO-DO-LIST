package com.taskflow.service;

import com.taskflow.dto.common.PagedResponse;
import com.taskflow.dto.task.TaskReorderRequest;
import com.taskflow.dto.task.TaskRequest;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import java.time.LocalDate;
import java.util.List;

public interface TaskService {

    PagedResponse<TaskResponse> searchTasks(
        Long userId,
        String search,
        String title,
        TaskStatus status,
        TaskPriority priority,
        Long categoryId,
        Boolean overdueOnly,
        LocalDate dueDate,
        LocalDate dueFrom,
        LocalDate dueTo,
        Boolean noDueDate,
        Integer recentDays,
        int page,
        int size,
        String sortBy,
        String sortDir
    );

    List<TaskResponse> getAllTasksForExport(
        Long userId,
        String search,
        String title,
        TaskStatus status,
        TaskPriority priority,
        Long categoryId,
        Boolean overdueOnly,
        LocalDate dueDate,
        LocalDate dueFrom,
        LocalDate dueTo,
        Boolean noDueDate,
        Integer recentDays
    );

    TaskResponse getById(Long userId, Long taskId);

    TaskResponse create(Long userId, TaskRequest request);

    TaskResponse update(Long userId, Long taskId, TaskRequest request);

    TaskResponse updateStatus(Long userId, Long taskId, TaskStatus status);

    TaskResponse reschedule(Long userId, Long taskId, LocalDate newDueDate);

    TaskResponse skipOccurrence(Long userId, Long taskId);

    void delete(Long userId, Long taskId);

    void reorder(Long userId, TaskReorderRequest request);

    List<TaskResponse> getTodayTasks(Long userId);

    List<TaskResponse> getUpcomingTasks(Long userId, int days);

    List<TaskResponse> getCalendarTasks(Long userId, LocalDate startDate, LocalDate endDate);
}
