package com.taskflow.dto.recommendation;

import java.util.List;

public record SmartRecommendationResponse(
    String summaryMessage,
    int totalActiveTasks,
    int pendingCount,
    int inProgressCount,
    int overdueCount,
    int highPriorityCount,
    int dueTodayCount,
    int dueTomorrowCount,
    RecommendedTaskItem topRecommendation,
    List<RecommendedTaskItem> recommendedTasks,
    List<RecommendedTaskItem> highPriorityTasks,
    List<RecommendedTaskItem> approachingDeadlineTasks,
    List<RecommendedTaskItem> overdueTasks,
    List<OverloadedDayItem> overloadedDays,
    List<RecommendationInsight> insights
) {}
