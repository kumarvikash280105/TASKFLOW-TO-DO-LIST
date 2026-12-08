package com.taskflow.dto.analytics;

import com.taskflow.entity.enums.TaskPriority;

public record PriorityBreakdownItem(
    TaskPriority priority,
    long totalTasks,
    long completedTasks
) {}
