package com.taskflow.dto.task;

import com.taskflow.entity.enums.RecurrenceType;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record TaskRequest(
    @NotBlank(message = "Task title is required")
    @Size(min = 1, max = 200, message = "Task title must not exceed 200 characters")
    String title,

    @Size(max = 5000, message = "Description must not exceed 5000 characters")
    String description,

    Long categoryId,
    TaskPriority priority,
    TaskStatus status,
    LocalDate startDate,
    LocalDate dueDate,
    LocalTime dueTime,
    LocalDateTime reminderAt,

    @Size(max = 5000, message = "Notes must not exceed 5000 characters")
    String notes,

    RecurrenceType recurrenceType,

    @Min(value = 1, message = "Recurrence interval must be at least 1")
    @Max(value = 365, message = "Recurrence interval must not exceed 365")
    Integer recurrenceInterval,

    LocalDate recurrenceEndDate,

    Integer sortOrder
) {}
