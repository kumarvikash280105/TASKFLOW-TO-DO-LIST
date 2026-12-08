package com.taskflow.service.impl;

import com.taskflow.dto.gamification.*;
import com.taskflow.entity.DailyGoal;
import com.taskflow.entity.User;
import com.taskflow.entity.UserAchievement;
import com.taskflow.entity.UserGamification;
import com.taskflow.entity.enums.PomodoroSessionType;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.*;
import com.taskflow.service.DailyGoalService;
import com.taskflow.service.GamificationService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GamificationServiceImpl implements GamificationService {

    private static final int XP_PER_LEVEL = 250;

    private record BadgeDefinition(
        String code,
        String title,
        String description,
        int xpReward,
        String icon
    ) {}

    private static final List<BadgeDefinition> BADGE_CATALOG = List.of(
        new BadgeDefinition("FIRST_TASK", "First Step", "Complete your very first task", 25, "bi-check2-circle"),
        new BadgeDefinition("COMPLETE_5_TASKS", "Task Sprinter", "Complete 5 tasks", 50, "bi-lightning-charge"),
        new BadgeDefinition("COMPLETE_25_TASKS", "Task Centurion", "Complete 25 tasks", 150, "bi-trophy"),
        new BadgeDefinition("DAILY_GOAL", "Daily Goal Achiever", "Complete your Daily Goal", 100, "bi-bullseye"),
        new BadgeDefinition("STREAK_7_DAYS", "Streak Warrior", "Maintain a 7-day productivity streak", 200, "bi-fire"),
        new BadgeDefinition("FOCUS_10_HOURS", "Focus Master Badge", "Accumulate 10 hours (600 min) of focus time", 250, "bi-stopwatch"),
        new BadgeDefinition("HABIT_10_LOGS", "Habit Builder", "Complete 10 daily habit check-ins", 100, "bi-grid-3x3-gap")
    );

    private final UserGamificationRepository gamificationRepository;
    private final UserAchievementRepository achievementRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final DailyGoalRepository dailyGoalRepository;
    private final HabitLogRepository habitLogRepository;
    private final PomodoroSessionRepository pomodoroRepository;
    private final DailyGoalService dailyGoalService;

    public GamificationServiceImpl(
        UserGamificationRepository gamificationRepository,
        UserAchievementRepository achievementRepository,
        UserRepository userRepository,
        TaskRepository taskRepository,
        DailyGoalRepository dailyGoalRepository,
        HabitLogRepository habitLogRepository,
        PomodoroSessionRepository pomodoroRepository,
        DailyGoalService dailyGoalService
    ) {
        this.gamificationRepository = gamificationRepository;
        this.achievementRepository = achievementRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.dailyGoalRepository = dailyGoalRepository;
        this.habitLogRepository = habitLogRepository;
        this.pomodoroRepository = pomodoroRepository;
        this.dailyGoalService = dailyGoalService;
    }

    @Override
    @Transactional
    public GamificationOverviewResponse getOverview(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        int completedTasks = (int) taskRepository.countByUserIdAndStatus(userId, TaskStatus.COMPLETED);
        List<DailyGoal> goals = dailyGoalRepository.findByUserIdOrderByGoalDateDesc(userId);
        int goalsAchieved = (int) goals.stream().filter(DailyGoal::isAchieved).count();
        int habitCheckins = (int) habitLogRepository.countByUserIdAndCompletedTrue(userId);
        int streakDays = dailyGoalService.calculateStreakDays(userId);

        LocalDateTime allTime = LocalDateTime.of(2000, 1, 1, 0, 0);
        long pomoMin = safeLong(pomodoroRepository.sumFocusMinutesSince(userId, PomodoroSessionType.WORK, allTime));
        long swSec = safeLong(pomodoroRepository.sumElapsedSecondsSince(userId, PomodoroSessionType.STOPWATCH, allTime));
        long totalFocusMinutes = pomoMin + Math.round(swSec / 60.0);

        unlockIfEligible(user, "FIRST_TASK", completedTasks >= 1);
        unlockIfEligible(user, "COMPLETE_5_TASKS", completedTasks >= 5);
        unlockIfEligible(user, "COMPLETE_25_TASKS", completedTasks >= 25);
        unlockIfEligible(user, "DAILY_GOAL", goalsAchieved >= 1);
        unlockIfEligible(user, "STREAK_7_DAYS", streakDays >= 7);
        unlockIfEligible(user, "FOCUS_10_HOURS", totalFocusMinutes >= 600);
        unlockIfEligible(user, "HABIT_10_LOGS", habitCheckins >= 10);

        List<UserAchievement> unlockedEntities = achievementRepository.findByUserIdOrderByUnlockedAtDesc(userId);
        Map<String, UserAchievement> unlockedMap = new HashMap<>();
        int achievementXp = 0;
        for (UserAchievement ua : unlockedEntities) {
            unlockedMap.put(ua.getBadgeCode(), ua);
            achievementXp += ua.getXpReward();
        }

        LocalDate weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        LocalDateTime weekStartDt = weekStart.atStartOfDay();

        long weeklyTasksDone = taskRepository.countCompletedSince(userId, TaskStatus.COMPLETED, weekStartDt);
        long weeklyFocusMin = safeLong(pomodoroRepository.sumFocusMinutesSince(userId, PomodoroSessionType.WORK, weekStartDt))
            + Math.round(safeLong(pomodoroRepository.sumElapsedSecondsSince(userId, PomodoroSessionType.STOPWATCH, weekStartDt)) / 60.0);
        long weeklyHabitLogs = habitLogRepository.findByUserIdAndLogDateBetweenAndCompletedTrue(userId, weekStart, weekEnd).size();

        List<WeeklyChallengeResponse> challenges = List.of(
            challenge("Weekly Task Sprint", "Complete 5 tasks this week", weeklyTasksDone, 5, 75),
            challenge("Deep Work Focus Challenge", "Log 120 focus minutes this week", weeklyFocusMin, 120, 100),
            challenge("Weekly Habit Consistency", "Log 7 habit check-ins this week", weeklyHabitLogs, 7, 80)
        );

        int challengeXp = challenges.stream().filter(WeeklyChallengeResponse::completed).mapToInt(WeeklyChallengeResponse::xpReward).sum();
        int activityXp = (completedTasks * 15) + (habitCheckins * 10) + (int) (totalFocusMinutes * 2);
        int totalXp = activityXp + achievementXp + challengeXp;
        int currentLevel = (totalXp / XP_PER_LEVEL) + 1;
        int levelProgressXp = totalXp % XP_PER_LEVEL;
        int levelPercent = (int) Math.round((levelProgressXp * 100.0) / XP_PER_LEVEL);

        UserGamification state = gamificationRepository.findByUserId(userId)
            .orElseGet(() -> {
                UserGamification g = new UserGamification();
                g.setUser(user);
                return g;
            });
        state.setTotalXp(totalXp);
        state.setCurrentLevel(currentLevel);
        state.setTasksCompletedCount(completedTasks);
        state.setGoalsAchievedCount(goalsAchieved);
        state.setHabitCheckinsCount(habitCheckins);
        state.setFocusMinutesTotal(totalFocusMinutes);
        gamificationRepository.save(state);

        List<AchievementResponse> achievementDtos = BADGE_CATALOG.stream()
            .map(def -> {
                UserAchievement unlocked = unlockedMap.get(def.code());
                return new AchievementResponse(
                    def.code(),
                    def.title(),
                    def.description(),
                    def.xpReward(),
                    def.icon(),
                    unlocked != null,
                    unlocked != null ? unlocked.getUnlockedAt() : null
                );
            })
            .toList();

        return new GamificationOverviewResponse(
            totalXp,
            currentLevel,
            resolveRank(currentLevel),
            levelProgressXp,
            XP_PER_LEVEL,
            levelPercent,
            completedTasks,
            goalsAchieved,
            habitCheckins,
            totalFocusMinutes,
            streakDays,
            unlockedEntities.size(),
            BADGE_CATALOG.size(),
            achievementDtos,
            challenges
        );
    }

    private void unlockIfEligible(User user, String code, boolean condition) {
        if (!condition || achievementRepository.existsByUserIdAndBadgeCode(user.getId(), code)) {
            return;
        }
        BADGE_CATALOG.stream()
            .filter(b -> b.code().equals(code))
            .findFirst()
            .ifPresent(def -> {
                UserAchievement ua = new UserAchievement();
                ua.setUser(user);
                ua.setBadgeCode(def.code());
                ua.setTitle(def.title());
                ua.setDescription(def.description());
                ua.setXpReward(def.xpReward());
                ua.setIcon(def.icon());
                achievementRepository.save(ua);
            });
    }

    private WeeklyChallengeResponse challenge(String title, String desc, long cur, long target, int xp) {
        int pct = target <= 0 ? 100 : (int) Math.min(100, Math.round((cur * 100.0) / target));
        return new WeeklyChallengeResponse(title, desc, cur, target, pct, xp, cur >= target);
    }

    private String resolveRank(int level) {
        if (level >= 10) return "Grandmaster";
        if (level >= 7) return "Productivity Architect";
        if (level >= 5) return "Focus Master";
        if (level >= 3) return "Momentum Builder";
        if (level == 2) return "Rising Achiever";
        return "Rookie Explorer";
    }

    private long safeLong(Long val) {
        return val != null ? val : 0L;
    }
}
