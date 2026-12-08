package com.taskflow.dto.recommendation;

import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import java.time.LocalDate;

public record RecommendedTaskItem(
    Long taskId,
    String title,
    TaskPriority priority,
    TaskStatus status,
    LocalDate dueDate,
    String categoryName,
    String categoryColor,
    int score,
    String reason,
    boolean overdue
) {}
