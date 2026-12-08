package com.taskflow.dto.template;

import com.taskflow.entity.enums.RecurrenceType;
import com.taskflow.entity.enums.TaskPriority;
import java.time.LocalDateTime;
import java.util.List;

public record TaskTemplateResponse(
    Long id,
    String name,
    String title,
    String description,
    Long categoryId,
    String categoryName,
    String categoryColor,
    TaskPriority priority,
    RecurrenceType recurrenceType,
    Integer recurrenceInterval,
    String notes,
    List<String> defaultSubtasks,
    LocalDateTime createdAt
) {}
