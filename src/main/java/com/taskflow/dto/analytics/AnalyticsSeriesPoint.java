package com.taskflow.dto.analytics;

public record AnalyticsSeriesPoint(
    String label,
    long completedCount,
    long createdCount
) {}
