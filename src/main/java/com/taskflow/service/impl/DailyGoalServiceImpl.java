package com.taskflow.service.impl;

import com.taskflow.dto.goal.DailyGoalRequest;
import com.taskflow.dto.goal.DailyGoalResponse;
import com.taskflow.entity.DailyGoal;
import com.taskflow.entity.Notification;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.UserPreference;
import com.taskflow.entity.enums.ActivityAction;
import com.taskflow.entity.enums.NotificationType;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.DailyGoalRepository;
import com.taskflow.repository.NotificationRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserPreferenceRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.DailyGoalService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailyGoalServiceImpl implements DailyGoalService {

    private final DailyGoalRepository dailyGoalRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final NotificationRepository notificationRepository;
    private final ActivityLogService activityLogService;

    public DailyGoalServiceImpl(
        DailyGoalRepository dailyGoalRepository,
        TaskRepository taskRepository,
        UserRepository userRepository,
        UserPreferenceRepository preferenceRepository,
        NotificationRepository notificationRepository,
        ActivityLogService activityLogService
    ) {
        this.dailyGoalRepository = dailyGoalRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.preferenceRepository = preferenceRepository;
        this.notificationRepository = notificationRepository;
        this.activityLogService = activityLogService;
    }

    @Override
    @Transactional
    public DailyGoalResponse getTodayGoal(Long userId) {
        syncTodayGoalProgress(userId);
        DailyGoal goal = getOrCreateForDate(userId, LocalDate.now());
        return TaskFlowMapper.toDailyGoalResponse(goal);
    }

    @Override
    @Transactional
    public DailyGoalResponse upsertGoal(Long userId, DailyGoalRequest request) {
        LocalDate date = request.goalDate() != null ? request.goalDate() : LocalDate.now();
        DailyGoal goal = getOrCreateForDate(userId, date);
        boolean wasAchieved = goal.isAchieved();
        int completedForDate = countCompletedOnDate(userId, date);
        boolean nowAchieved = completedForDate >= request.targetCount();

        goal.setTargetCount(request.targetCount());
        goal.setCompletedCount(completedForDate);
        goal.setAchieved(nowAchieved);
        DailyGoal saved = dailyGoalRepository.save(goal);

        if (date.equals(LocalDate.now()) && !wasAchieved && nowAchieved) {
            recordGoalAchievement(saved, completedForDate, date);
        }
        return TaskFlowMapper.toDailyGoalResponse(saved);
    }

    @Override
    @Transactional
    public List<DailyGoalResponse> getGoalHistory(Long userId) {
        syncTodayGoalProgress(userId);
        return dailyGoalRepository.findTop30ByUserIdOrderByGoalDateDesc(userId).stream()
            .map(TaskFlowMapper::toDailyGoalResponse)
            .toList();
    }

    @Override
    @Transactional
    public void syncTodayGoalProgress(Long userId) {
        LocalDate today = LocalDate.now();
        DailyGoal goal = getOrCreateForDate(userId, today);
        int completedToday = countCompletedOnDate(userId, today);
        boolean wasAchieved = goal.isAchieved();
        boolean nowAchieved = completedToday >= goal.getTargetCount();

        goal.setCompletedCount(completedToday);
        goal.setAchieved(nowAchieved);
        dailyGoalRepository.save(goal);

        if (!wasAchieved && nowAchieved) {
            recordGoalAchievement(goal, completedToday, today);
        }
    }

    private void recordGoalAchievement(DailyGoal goal, int completedToday, LocalDate date) {
        User user = goal.getUser();
        activityLogService.log(
            user,
            null,
            ActivityAction.GOAL_ACHIEVED,
            "DAILY_GOAL",
            "Achieved daily goal of " + goal.getTargetCount() + " completed tasks!"
        );
        String dedupKey = "goal-achieved-" + date;
        if (!notificationRepository.existsByUserIdAndDedupKey(user.getId(), dedupKey)) {
            Notification notification = new Notification();
            notification.setUser(user);
            notification.setTitle("Daily Goal Achieved!");
            notification.setMessage("Great work! You completed " + completedToday + " tasks today and hit your goal.");
            notification.setType(NotificationType.GOAL);
            notification.setDedupKey(dedupKey);
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public int calculateStreakDays(Long userId) {
        LocalDate today = LocalDate.now();
        List<Task> recentCompleted = taskRepository.findCompletedBetween(
            userId,
            TaskStatus.COMPLETED,
            today.minusDays(90).atStartOfDay(),
            today.atTime(LocalTime.MAX)
        );
        Set<LocalDate> activeDays = recentCompleted.stream()
            .filter(t -> t.getCompletedAt() != null)
            .map(t -> t.getCompletedAt().toLocalDate())
            .collect(Collectors.toSet());

        int streak = 0;
        LocalDate cursor = activeDays.contains(today) ? today : today.minusDays(1);
        while (activeDays.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private DailyGoal getOrCreateForDate(Long userId, LocalDate date) {
        return dailyGoalRepository.findByUserIdAndGoalDate(userId, date).orElseGet(() -> {
            User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
            int defaultTarget = preferenceRepository.findByUserId(userId)
                .map(UserPreference::getDefaultDailyGoal)
                .orElse(5);
            DailyGoal g = new DailyGoal();
            g.setUser(user);
            g.setGoalDate(date);
            g.setTargetCount(defaultTarget);
            g.setCompletedCount(countCompletedOnDate(userId, date));
            g.setAchieved(g.getCompletedCount() >= defaultTarget);
            return dailyGoalRepository.save(g);
        });
    }

    private int countCompletedOnDate(Long userId, LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.atTime(LocalTime.MAX);
        return taskRepository.findCompletedBetween(userId, TaskStatus.COMPLETED, start, end).size();
    }
}
