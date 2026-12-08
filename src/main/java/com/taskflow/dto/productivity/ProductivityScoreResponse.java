package com.taskflow.dto.productivity;

public record ProductivityScoreResponse(
    int score,
    String grade,
    int taskCompletionPoints,
    int focusTimePoints,
    int streakGoalPoints,
    int habitPoints,
    double totalFocusHoursAllTime,
    double weeklyFocusHours,
    double todayFocusHours,
    long pomodoroFocusMinutes,
    long stopwatchFocusMinutes,
    int taskStreakDays,
    int habitStreakDays,
    String advice
) {}
