package com.taskflow.dto.gamification;

import java.util.List;

public record GamificationOverviewResponse(
    int totalXp,
    int currentLevel,
    String rankTitle,
    int levelProgressXp,
    int nextLevelXp,
    int levelProgressPercent,
    int tasksCompletedCount,
    int goalsAchievedCount,
    int habitCheckinsCount,
    long focusMinutesTotal,
    int currentStreakDays,
    int unlockedBadgeCount,
    int totalBadgeCount,
    List<AchievementResponse> achievements,
    List<WeeklyChallengeResponse> weeklyChallenges
) {}
