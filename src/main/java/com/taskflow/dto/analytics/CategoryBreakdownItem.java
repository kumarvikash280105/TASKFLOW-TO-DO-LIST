package com.taskflow.dto.analytics;

public record CategoryBreakdownItem(
    Long categoryId,
    String categoryName,
    String color,
    long totalTasks,
    long completedTasks
) {}
