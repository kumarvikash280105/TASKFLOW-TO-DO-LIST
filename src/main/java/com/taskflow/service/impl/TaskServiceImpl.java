package com.taskflow.service.impl;

import com.taskflow.config.CacheConfig;
import com.taskflow.dto.common.PagedResponse;
import com.taskflow.dto.task.TaskReorderRequest;
import com.taskflow.dto.task.TaskRequest;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.entity.*;
import com.taskflow.entity.enums.*;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.*;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.DailyGoalService;
import com.taskflow.service.TaskService;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskServiceImpl implements TaskService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "dueDate", "priority", "status", "createdAt", "updatedAt", "title", "sortOrder"
    );

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final SubtaskRepository subtaskRepository;
    private final ReminderRepository reminderRepository;
    private final AttachmentRepository attachmentRepository;
    private final NoteRepository noteRepository;
    private final PomodoroSessionRepository pomodoroRepository;
    private final ActivityLogService activityLogService;
    private final DailyGoalService dailyGoalService;

    public TaskServiceImpl(
        TaskRepository taskRepository,
        UserRepository userRepository,
        CategoryRepository categoryRepository,
        SubtaskRepository subtaskRepository,
        ReminderRepository reminderRepository,
        AttachmentRepository attachmentRepository,
        NoteRepository noteRepository,
        PomodoroSessionRepository pomodoroRepository,
        ActivityLogService activityLogService,
        DailyGoalService dailyGoalService
    ) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.subtaskRepository = subtaskRepository;
        this.reminderRepository = reminderRepository;
        this.attachmentRepository = attachmentRepository;
        this.noteRepository = noteRepository;
        this.pomodoroRepository = pomodoroRepository;
        this.activityLogService = activityLogService;
        this.dailyGoalService = dailyGoalService;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> searchTasks(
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
    ) {
        String safeSort = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : "sortOrder";
        boolean isDesc = "desc".equalsIgnoreCase(sortDir);
        boolean customCriteriaSort = Set.of("priority", "dueDate", "title").contains(safeSort);

        Pageable pageable = customCriteriaSort
            ? PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)))
            : PageRequest.of(
                Math.max(0, page),
                Math.min(100, Math.max(1, size)),
                Sort.by(isDesc ? Sort.Direction.DESC : Sort.Direction.ASC, safeSort)
                    .and(Sort.by(Sort.Direction.DESC, "createdAt"))
            );

        Specification<Task> spec = buildSpec(
            userId, search, title, status, priority, categoryId,
            overdueOnly, dueDate, dueFrom, dueTo, noDueDate, recentDays,
            customCriteriaSort ? safeSort : null,
            isDesc
        );
        Page<Task> result = taskRepository.findAll(spec, pageable);
        List<TaskResponse> items = result.getContent().stream().map(this::toTaskResponse).toList();
        return new PagedResponse<>(
            items,
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages(),
            result.isLast()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getAllTasksForExport(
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
    ) {
        Specification<Task> spec = buildSpec(
            userId, search, title, status, priority, categoryId,
            overdueOnly, dueDate, dueFrom, dueTo, noDueDate, recentDays,
            null, false
        );
        return taskRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "dueDate", "sortOrder")).stream()
            .map(this::toTaskResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TaskResponse getById(Long userId, Long taskId) {
        Task task = getTaskOwnedOrThrow(userId, taskId);
        return toTaskResponse(task);
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId")
    })
    public TaskResponse create(Long userId, TaskRequest request) {
        validateDates(request.startDate(), request.dueDate());
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Task task = new Task();
        task.setUser(user);
        applyRequestFields(userId, task, request);

        if (task.getStatus() == TaskStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.now());
        }

        Task saved = taskRepository.save(task);
        syncCustomReminder(saved, user);
        activityLogService.log(user, saved.getId(), ActivityAction.CREATED, "TASK", "Created task '" + saved.getTitle() + "'");

        if (saved.getStatus() == TaskStatus.COMPLETED) {
            dailyGoalService.syncTodayGoalProgress(userId);
        }
        return toTaskResponse(saved);
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId")
    })
    public TaskResponse update(Long userId, Long taskId, TaskRequest request) {
        validateDates(request.startDate(), request.dueDate());
        Task task = getTaskOwnedOrThrow(userId, taskId);
        TaskStatus previousStatus = task.getStatus();

        applyRequestFields(userId, task, request);
        handleCompletionTransition(task, previousStatus, task.getStatus());

        Task saved = taskRepository.save(task);
        syncCustomReminder(saved, task.getUser());
        activityLogService.log(
            task.getUser(),
            saved.getId(),
            saved.getStatus() == TaskStatus.COMPLETED && previousStatus != TaskStatus.COMPLETED
                ? ActivityAction.COMPLETED
                : ActivityAction.UPDATED,
            "TASK",
            "Updated task '" + saved.getTitle() + "'"
        );

        dailyGoalService.syncTodayGoalProgress(userId);
        return toTaskResponse(saved);
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId")
    })
    public TaskResponse updateStatus(Long userId, Long taskId, TaskStatus newStatus) {
        Task task = getTaskOwnedOrThrow(userId, taskId);
        TaskStatus previousStatus = task.getStatus();
        if (previousStatus == newStatus) {
            return toTaskResponse(task);
        }

        task.setStatus(newStatus);
        handleCompletionTransition(task, previousStatus, newStatus);
        Task saved = taskRepository.save(task);

        ActivityAction action = newStatus == TaskStatus.COMPLETED ? ActivityAction.COMPLETED : ActivityAction.STATUS_CHANGED;
        activityLogService.log(
            task.getUser(),
            saved.getId(),
            action,
            "TASK",
            "Marked '" + saved.getTitle() + "' as " + newStatus.name()
        );
        dailyGoalService.syncTodayGoalProgress(userId);
        return toTaskResponse(saved);
    }

    @Override
    @Transactional
    public TaskResponse reschedule(Long userId, Long taskId, LocalDate newDueDate) {
        Task task = getTaskOwnedOrThrow(userId, taskId);
        if (task.getStartDate() != null && newDueDate != null && newDueDate.isBefore(task.getStartDate())) {
            task.setStartDate(newDueDate);
        }
        task.setDueDate(newDueDate);
        Task saved = taskRepository.save(task);
        activityLogService.log(
            task.getUser(),
            saved.getId(),
            ActivityAction.UPDATED,
            "TASK",
            "Rescheduled '" + saved.getTitle() + "' to " + (newDueDate != null ? newDueDate : "Unscheduled")
        );
        return toTaskResponse(saved);
    }

    @Override
    @Transactional
    public TaskResponse skipOccurrence(Long userId, Long taskId) {
        Task task = getTaskOwnedOrThrow(userId, taskId);
        if (task.getRecurrenceType() == null || task.getRecurrenceType() == RecurrenceType.NONE) {
            throw new BadRequestException("Only recurring tasks can skip an occurrence.");
        }
        int interval = Math.max(1, task.getRecurrenceInterval() != null ? task.getRecurrenceInterval() : 1);
        LocalDate baseDue = task.getDueDate() != null ? task.getDueDate() : LocalDate.now();
        LocalDate nextDue = advanceDate(baseDue, task.getRecurrenceType(), interval);
        if (task.getRecurrenceEndDate() != null && nextDue.isAfter(task.getRecurrenceEndDate())) {
            throw new BadRequestException("Next occurrence exceeds the recurrence end date (" + task.getRecurrenceEndDate() + ").");
        }
        task.setDueDate(nextDue);
        if (task.getStartDate() != null) {
            task.setStartDate(advanceDate(task.getStartDate(), task.getRecurrenceType(), interval));
        }
        if (task.getReminderAt() != null) {
            task.setReminderAt(advanceDateTime(task.getReminderAt(), task.getRecurrenceType(), interval));
        }
        Task saved = taskRepository.save(task);
        syncCustomReminder(saved, saved.getUser());
        activityLogService.log(
            saved.getUser(),
            saved.getId(),
            ActivityAction.UPDATED,
            "TASK",
            "Skipped occurrence for '" + saved.getTitle() + "' (next due " + nextDue + ")"
        );
        return toTaskResponse(saved);
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId")
    })
    public void delete(Long userId, Long taskId) {
        Task task = getTaskOwnedOrThrow(userId, taskId);
        User user = task.getUser();
        String title = task.getTitle();
        noteRepository.detachTask(taskId);
        pomodoroRepository.detachTask(taskId);
        attachmentRepository.findByTaskIdAndUserIdOrderByCreatedAtDesc(taskId, userId)
            .forEach(a -> com.taskflow.util.FileStorageUtil.deleteIfExists(a.getStoragePath()));
        taskRepository.delete(task);
        activityLogService.log(user, null, ActivityAction.DELETED, "TASK", "Deleted task '" + title + "'");
        dailyGoalService.syncTodayGoalProgress(userId);
    }

    @Override
    @Transactional
    public void reorder(Long userId, TaskReorderRequest request) {
        List<Long> ids = request.orderedTaskIds();
        for (int i = 0; i < ids.size(); i++) {
            final int order = i;
            taskRepository.findByIdAndUserId(ids.get(i), userId).ifPresent(task -> {
                task.setSortOrder(order);
                taskRepository.save(task);
            });
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getTodayTasks(Long userId) {
        return taskRepository.findTodayTasks(userId, LocalDate.now()).stream()
            .map(this::toTaskResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getUpcomingTasks(Long userId, int days) {
        LocalDate today = LocalDate.now();
        LocalDate end = today.plusDays(Math.max(1, Math.min(90, days)));
        return taskRepository.findUpcomingTasks(
            userId,
            today,
            end,
            List.of(TaskStatus.COMPLETED, TaskStatus.CANCELLED)
        ).stream().map(this::toTaskResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getCalendarTasks(Long userId, LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date cannot be before start date.");
        }
        return taskRepository.findCalendarTasks(userId, startDate, endDate).stream()
            .map(this::toTaskResponse)
            .toList();
    }

    private Specification<Task> buildSpec(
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
        String customSortBy,
        boolean isDesc
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("notes"), "")), pattern)
                ));
            }
            if (title != null && !title.isBlank()) {
                String titlePattern = "%" + title.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("title")), titlePattern));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (Boolean.TRUE.equals(overdueOnly)) {
                predicates.add(cb.lessThan(root.get("dueDate"), LocalDate.now()));
                predicates.add(root.get("status").in(TaskStatus.PENDING, TaskStatus.IN_PROGRESS, TaskStatus.ON_HOLD));
            }
            if (Boolean.TRUE.equals(noDueDate)) {
                predicates.add(cb.isNull(root.get("dueDate")));
            } else {
                if (dueDate != null) {
                    predicates.add(cb.equal(root.get("dueDate"), dueDate));
                }
                if (dueFrom != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("dueDate"), dueFrom));
                }
                if (dueTo != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("dueDate"), dueTo));
                }
            }
            if (recentDays != null && recentDays > 0) {
                LocalDateTime since = LocalDateTime.now().minusDays(recentDays);
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), since));
            }

            if (customSortBy != null && query != null
                    && query.getResultType() != Long.class && query.getResultType() != long.class) {
                switch (customSortBy) {
                    case "priority" -> {
                        var prioExpr = cb.<Integer>selectCase()
                            .when(cb.equal(root.get("priority"), TaskPriority.HIGH), 1)
                            .when(cb.equal(root.get("priority"), TaskPriority.MEDIUM), 2)
                            .otherwise(3);
                        query.orderBy(
                            isDesc ? cb.desc(prioExpr) : cb.asc(prioExpr),
                            cb.desc(root.get("createdAt"))
                        );
                    }
                    case "dueDate" -> {
                        var nullLastExpr = cb.<Integer>selectCase()
                            .when(cb.isNull(root.get("dueDate")), 1)
                            .otherwise(0);
                        query.orderBy(
                            cb.asc(nullLastExpr),
                            isDesc ? cb.desc(root.get("dueDate")) : cb.asc(root.get("dueDate")),
                            cb.asc(root.get("sortOrder")),
                            cb.asc(root.get("id"))
                        );
                    }
                    case "title" -> {
                        var lowerTitle = cb.lower(root.get("title"));
                        query.orderBy(
                            isDesc ? cb.desc(lowerTitle) : cb.asc(lowerTitle),
                            cb.desc(root.get("createdAt"))
                        );
                    }
                    default -> {
                    }
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private void applyRequestFields(Long userId, Task task, TaskRequest request) {
        task.setTitle(request.title().trim());
        task.setDescription(request.description() != null ? request.description().trim() : null);
        task.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
        task.setStatus(request.status() != null ? request.status() : TaskStatus.PENDING);
        task.setStartDate(request.startDate());
        task.setDueDate(request.dueDate());
        task.setDueTime(request.dueTime());
        task.setReminderAt(request.reminderAt());
        task.setNotes(request.notes() != null ? request.notes().trim() : null);
        task.setRecurrenceType(request.recurrenceType() != null ? request.recurrenceType() : RecurrenceType.NONE);
        task.setRecurrenceInterval(request.recurrenceInterval() != null ? request.recurrenceInterval() : 1);
        task.setRecurrenceEndDate(request.recurrenceEndDate());
        if (request.sortOrder() != null) {
            task.setSortOrder(request.sortOrder());
        }

        if (request.categoryId() != null) {
            Category category = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Selected category not found."));
            task.setCategory(category);
        } else {
            task.setCategory(null);
        }
    }

    private void handleCompletionTransition(Task task, TaskStatus previousStatus, TaskStatus newStatus) {
        if (newStatus == TaskStatus.COMPLETED && previousStatus != TaskStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.now());
            spawnNextRecurrenceIfNeeded(task);
        } else if (newStatus != TaskStatus.COMPLETED && previousStatus == TaskStatus.COMPLETED) {
            task.setCompletedAt(null);
        }
    }

    private void spawnNextRecurrenceIfNeeded(Task completedTask) {
        if (completedTask.getRecurrenceType() == null || completedTask.getRecurrenceType() == RecurrenceType.NONE) {
            return;
        }
        int interval = Math.max(1, completedTask.getRecurrenceInterval() != null ? completedTask.getRecurrenceInterval() : 1);
        LocalDate baseDue = completedTask.getDueDate() != null ? completedTask.getDueDate() : LocalDate.now();
        LocalDate nextDue = advanceDate(baseDue, completedTask.getRecurrenceType(), interval);
        if (completedTask.getRecurrenceEndDate() != null && nextDue.isAfter(completedTask.getRecurrenceEndDate())) {
            return;
        }
        LocalDate nextStart = completedTask.getStartDate() != null
            ? advanceDate(completedTask.getStartDate(), completedTask.getRecurrenceType(), interval)
            : null;
        LocalDateTime nextReminder = completedTask.getReminderAt() != null
            ? advanceDateTime(completedTask.getReminderAt(), completedTask.getRecurrenceType(), interval)
            : null;

        Task next = new Task();
        next.setUser(completedTask.getUser());
        next.setCategory(completedTask.getCategory());
        next.setTitle(completedTask.getTitle());
        next.setDescription(completedTask.getDescription());
        next.setPriority(completedTask.getPriority());
        next.setStatus(TaskStatus.PENDING);
        next.setStartDate(nextStart);
        next.setDueDate(nextDue);
        next.setDueTime(completedTask.getDueTime());
        next.setReminderAt(nextReminder);
        next.setNotes(completedTask.getNotes());
        next.setRecurrenceType(completedTask.getRecurrenceType());
        next.setRecurrenceInterval(interval);
        next.setRecurrenceEndDate(completedTask.getRecurrenceEndDate());
        next.setSortOrder(completedTask.getSortOrder());

        Task savedNext = taskRepository.save(next);
        List<Subtask> originalSubs = subtaskRepository.findByTaskIdOrderBySortOrderAscIdAsc(completedTask.getId());
        for (Subtask s : originalSubs) {
            Subtask copy = new Subtask();
            copy.setTask(savedNext);
            copy.setTitle(s.getTitle());
            copy.setCompleted(false);
            copy.setSortOrder(s.getSortOrder());
            subtaskRepository.save(copy);
        }
        syncCustomReminder(savedNext, savedNext.getUser());
    }

    private static LocalDate advanceDate(LocalDate date, RecurrenceType type, int interval) {
        return switch (type) {
            case DAILY -> date.plusDays(interval);
            case WEEKLY -> date.plusWeeks(interval);
            case MONTHLY -> date.plusMonths(interval);
            case NONE -> date;
        };
    }

    private static LocalDateTime advanceDateTime(LocalDateTime dt, RecurrenceType type, int interval) {
        return switch (type) {
            case DAILY -> dt.plusDays(interval);
            case WEEKLY -> dt.plusWeeks(interval);
            case MONTHLY -> dt.plusMonths(interval);
            case NONE -> dt;
        };
    }

    private void syncCustomReminder(Task task, User user) {
        reminderRepository.deleteByTaskIdAndSentFalse(task.getId());
        if (task.getReminderAt() != null && task.getStatus() != TaskStatus.COMPLETED && task.getStatus() != TaskStatus.CANCELLED) {
            Reminder reminder = new Reminder();
            reminder.setTask(task);
            reminder.setUser(user);
            reminder.setRemindAt(task.getReminderAt());
            reminder.setType(ReminderType.CUSTOM);
            reminder.setMessage("Reminder for task: " + task.getTitle());
            reminderRepository.save(reminder);
        }
    }

    private void validateDates(LocalDate startDate, LocalDate dueDate) {
        if (startDate != null && dueDate != null && dueDate.isBefore(startDate)) {
            throw new BadRequestException("Due date cannot be earlier than start date.");
        }
    }

    private Task getTaskOwnedOrThrow(Long userId, Long taskId) {
        return taskRepository.findByIdAndUserId(taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }

    private TaskResponse toTaskResponse(Task task) {
        List<Subtask> subtasks = subtaskRepository.findByTaskIdOrderBySortOrderAscIdAsc(task.getId());
        long attachmentCount = attachmentRepository.findByTaskIdAndUserIdOrderByCreatedAtDesc(
            task.getId(), task.getUser().getId()
        ).size();
        return TaskFlowMapper.toTaskResponse(task, subtasks, attachmentCount);
    }
}
