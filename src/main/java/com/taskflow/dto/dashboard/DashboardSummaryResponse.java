package com.taskflow.dto.dashboard;

public record DashboardSummaryResponse(
    long totalTasks,
    long completedTasks,
    long pendingTasks,
    long inProgressTasks,
    long overdueTasks,
    long onHoldTasks,
    long cancelledTasks,
    long weeklyCompletedTasks,
    long monthlyCompletedTasks,
    double completionPercentage,
    int dailyGoalTarget,
    int dailyGoalCompleted,
    int dailyGoalProgressPercent,
    boolean dailyGoalAchieved,
    int productivityStreakDays,
    long unreadNotifications,
    String motivationalQuote
) {}
