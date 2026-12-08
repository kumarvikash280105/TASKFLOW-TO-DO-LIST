package com.taskflow.dto.gamification;

public record WeeklyChallengeResponse(
    String title,
    String description,
    long currentProgress,
    long targetProgress,
    int progressPercent,
    int xpReward,
    boolean completed
) {}
