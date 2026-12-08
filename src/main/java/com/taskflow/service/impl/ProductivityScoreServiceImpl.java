package com.taskflow.service.impl;

import com.taskflow.config.CacheConfig;
import com.taskflow.dto.goal.DailyGoalResponse;
import com.taskflow.dto.habit.HabitDashboardResponse;
import com.taskflow.dto.habit.HabitResponse;
import com.taskflow.dto.productivity.ProductivityScoreResponse;
import com.taskflow.entity.Task;
import com.taskflow.entity.enums.PomodoroSessionType;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.repository.PomodoroSessionRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.service.DailyGoalService;
import com.taskflow.service.HabitService;
import com.taskflow.service.ProductivityScoreService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductivityScoreServiceImpl implements ProductivityScoreService {

    private final TaskRepository taskRepository;
    private final PomodoroSessionRepository pomodoroRepository;
    private final DailyGoalService dailyGoalService;
    private final HabitService habitService;

    public ProductivityScoreServiceImpl(
        TaskRepository taskRepository,
        PomodoroSessionRepository pomodoroRepository,
        DailyGoalService dailyGoalService,
        HabitService habitService
    ) {
        this.taskRepository = taskRepository;
        this.pomodoroRepository = pomodoroRepository;
        this.dailyGoalService = dailyGoalService;
        this.habitService = habitService;
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId")
    public ProductivityScoreResponse calculateScore(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDateTime allTimeSince = LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime weekSince = today.minusDays(6).atStartOfDay();
        LocalDateTime todaySince = today.atStartOfDay();

        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        long activeTotal = tasks.stream().filter(t -> t.getStatus() != TaskStatus.CANCELLED).count();
        long completedTotal = tasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long completedThisWeek = tasks.stream()
            .filter(t -> t.getStatus() == TaskStatus.COMPLETED
                && t.getCompletedAt() != null
                && !t.getCompletedAt().isBefore(weekSince))
            .count();

        double completionRate = activeTotal == 0 ? 0.0 : (double) completedTotal / activeTotal;
        int taskCompletionPoints = activeTotal == 0
            ? 0
            : (int) Math.min(40, Math.round(completionRate * 25.0) + Math.min(15, completedThisWeek * 3));

        long pomoAllMin = safeLong(pomodoroRepository.sumFocusMinutesSince(userId, PomodoroSessionType.WORK, allTimeSince));
        long pomoWeekMin = safeLong(pomodoroRepository.sumFocusMinutesSince(userId, PomodoroSessionType.WORK, weekSince));
        long pomoTodayMin = safeLong(pomodoroRepository.sumFocusMinutesSince(userId, PomodoroSessionType.WORK, todaySince));

        long swAllSec = safeLong(pomodoroRepository.sumElapsedSecondsSince(userId, PomodoroSessionType.STOPWATCH, allTimeSince));
        long swWeekSec = safeLong(pomodoroRepository.sumElapsedSecondsSince(userId, PomodoroSessionType.STOPWATCH, weekSince));
        long swTodaySec = safeLong(pomodoroRepository.sumElapsedSecondsSince(userId, PomodoroSessionType.STOPWATCH, todaySince));

        double totalFocusHoursAllTime = round1((pomoAllMin * 60.0 + swAllSec) / 3600.0);
        double weeklyFocusHours = round1((pomoWeekMin * 60.0 + swWeekSec) / 3600.0);
        double todayFocusHours = round1((pomoTodayMin * 60.0 + swTodaySec) / 3600.0);
        long stopwatchFocusMinutes = Math.round(swAllSec / 60.0);

        int focusTimePoints = (int) Math.min(25, Math.round((weeklyFocusHours / 10.0) * 25.0));

        int taskStreakDays = dailyGoalService.calculateStreakDays(userId);
        DailyGoalResponse todayGoal = dailyGoalService.getTodayGoal(userId);
        double goalPct = todayGoal.targetCount() <= 0
            ? 0.0
            : Math.min(1.0, (double) todayGoal.completedCount() / todayGoal.targetCount());
        int streakGoalPoints = (int) Math.min(20, Math.min(14, taskStreakDays * 3) + Math.round(goalPct * 6.0));

        HabitDashboardResponse habitDash = habitService.getDashboard(userId);
        double avgHabitWeekly = habitDash.habits().isEmpty()
            ? 0.0
            : habitDash.habits().stream().mapToDouble(HabitResponse::weeklyProgressPercent).average().orElse(0.0);
        int habitPoints = (int) Math.min(15, Math.round((avgHabitWeekly / 100.0) * 15.0));

        int totalScore = Math.min(100, taskCompletionPoints + focusTimePoints + streakGoalPoints + habitPoints);
        String grade = resolveGrade(totalScore);
        String advice = buildAdvice(
            activeTotal,
            taskCompletionPoints,
            focusTimePoints,
            streakGoalPoints,
            habitPoints,
            habitDash.totalHabits()
        );

        return new ProductivityScoreResponse(
            totalScore,
            grade,
            taskCompletionPoints,
            focusTimePoints,
            streakGoalPoints,
            habitPoints,
            totalFocusHoursAllTime,
            weeklyFocusHours,
            todayFocusHours,
            pomoAllMin,
            stopwatchFocusMinutes,
            taskStreakDays,
            habitDash.bestCurrentStreak(),
            advice
        );
    }

    private long safeLong(Long value) {
        return value != null ? value : 0L;
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private String resolveGrade(int score) {
        if (score >= 90) return "S (Elite)";
        if (score >= 75) return "A (High Performer)";
        if (score >= 60) return "B (Steady)";
        if (score >= 40) return "C (Building)";
        return "D (Starter)";
    }

    private String buildAdvice(
        long activeTotal,
        int taskPts,
        int focusPts,
        int streakPts,
        int habitPts,
        int totalHabits
    ) {
        if (activeTotal == 0 && focusPts == 0 && totalHabits == 0) {
            return "Create your first task, log a focus session, or add starter habits to build your score.";
        }
        if (focusPts < 10) {
            return "Log a Pomodoro or Stopwatch focus session to boost your Focus Time pillar (up to 25 pts).";
        }
        if (totalHabits == 0) {
            return "Add daily habits in Habit Tracker to unlock up to 15 extra consistency points.";
        }
        if (habitPts < 8) {
            return "Check off today's daily habits to push your habit streak and score higher.";
        }
        if (streakPts < 12) {
            return "Hit your daily task goal consecutively to grow your Streak & Goal Consistency score.";
        }
        if (taskPts < 25) {
            return "Complete high-priority pending tasks this week to maximize your Task Completion score.";
        }
        return "Outstanding rhythm across tasks, focus sessions, goals, and habits!";
    }
}
