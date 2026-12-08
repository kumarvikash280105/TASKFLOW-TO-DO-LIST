package com.taskflow.dto.habit;

import java.util.List;

public record HabitDashboardResponse(
    List<HabitResponse> habits,
    int totalHabits,
    int completedTodayCount,
    int bestCurrentStreak,
    int bestLongestStreak,
    List<HeatmapDayDto> heatmap
) {}
