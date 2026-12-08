package com.taskflow.dto.gamification;

import java.time.LocalDateTime;

public record AchievementResponse(
    String badgeCode,
    String title,
    String description,
    int xpReward,
    String icon,
    boolean unlocked,
    LocalDateTime unlockedAt
) {}
