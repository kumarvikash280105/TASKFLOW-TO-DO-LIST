package com.taskflow.dto.analytics;

import java.util.List;

public record AnalyticsOverviewResponse(
    List<AnalyticsSeriesPoint> dailySeries,
    List<AnalyticsSeriesPoint> weeklySeries,
    List<AnalyticsSeriesPoint> monthlySeries,
    long totalTasks,
    long completedTasks,
    long pendingTasks,
    long inProgressTasks,
    long overdueTasks,
    double productivityPercentage,
    String mostProductiveDay,
    List<CategoryBreakdownItem> categoryDistribution,
    List<PriorityBreakdownItem> priorityDistribution,
    int currentStreakDays,
    long totalFocusMinutesThisWeek
) {}
