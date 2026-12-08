package com.taskflow.service.impl;

import com.taskflow.dto.dashboard.ActivityLogResponse;
import com.taskflow.dto.dashboard.DashboardSummaryResponse;
import com.taskflow.dto.goal.DailyGoalResponse;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.entity.UserPreference;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.ActivityLogRepository;
import com.taskflow.repository.NotificationRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserPreferenceRepository;
import com.taskflow.service.DailyGoalService;
import com.taskflow.service.DashboardService;
import com.taskflow.service.TaskService;
import com.taskflow.util.MotivationalQuotes;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final TaskRepository taskRepository;
    private final ActivityLogRepository activityLogRepository;
    private final NotificationRepository notificationRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final DailyGoalService dailyGoalService;
    private final TaskService taskService;

    public DashboardServiceImpl(
        TaskRepository taskRepository,
        ActivityLogRepository activityLogRepository,
        NotificationRepository notificationRepository,
        UserPreferenceRepository preferenceRepository,
        DailyGoalService dailyGoalService,
        TaskService taskService
    ) {
        this.taskRepository = taskRepository;
        this.activityLogRepository = activityLogRepository;
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.dailyGoalService = dailyGoalService;
        this.taskService = taskService;
    }

    @Override
    @Transactional
    public DashboardSummaryResponse getSummary(Long userId) {
        long total = taskRepository.countByUserId(userId);
        long completed = taskRepository.countByUserIdAndStatus(userId, TaskStatus.COMPLETED);
        long pending = taskRepository.countByUserIdAndStatus(userId, TaskStatus.PENDING);
        long inProgress = taskRepository.countByUserIdAndStatus(userId, TaskStatus.IN_PROGRESS);
        long onHold = taskRepository.countByUserIdAndStatus(userId, TaskStatus.ON_HOLD);
        long cancelled = taskRepository.countByUserIdAndStatus(userId, TaskStatus.CANCELLED);
        long overdue = taskRepository.countOverdueByUserId(
            userId, LocalDate.now(), List.of(TaskStatus.COMPLETED, TaskStatus.CANCELLED)
        );

        LocalDateTime weekStart = LocalDate.now().minusDays(6).atStartOfDay();
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long weeklyCompleted = taskRepository.countCompletedSince(userId, TaskStatus.COMPLETED, weekStart);
        long monthlyCompleted = taskRepository.countCompletedSince(userId, TaskStatus.COMPLETED, monthStart);

        double completionPct = total == 0 ? 0.0 : Math.round((completed * 1000.0) / total) / 10.0;

        DailyGoalResponse todayGoal = dailyGoalService.getTodayGoal(userId);
        int streak = dailyGoalService.calculateStreakDays(userId);
        long unread = notificationRepository.countByUserIdAndReadFalse(userId);

        boolean quotesEnabled = preferenceRepository.findByUserId(userId)
            .map(UserPreference::isMotivationalQuotesEnabled)
            .orElse(true);
        String quote = quotesEnabled ? MotivationalQuotes.quoteForToday() : null;

        return new DashboardSummaryResponse(
            total,
            completed,
            pending,
            inProgress,
            overdue,
            onHold,
            cancelled,
            weeklyCompleted,
            monthlyCompleted,
            completionPct,
            todayGoal.targetCount(),
            todayGoal.completedCount(),
            todayGoal.progressPercentage(),
            todayGoal.achieved(),
            streak,
            unread,
            quote
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getTodayTasks(Long userId) {
        return taskService.getTodayTasks(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskResponse> getUpcomingTasks(Long userId) {
        return taskService.getUpcomingTasks(userId, 14);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActivityLogResponse> getRecentActivities(Long userId) {
        return activityLogRepository.findTop15ByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(TaskFlowMapper::toActivityResponse)
            .toList();
    }
}
