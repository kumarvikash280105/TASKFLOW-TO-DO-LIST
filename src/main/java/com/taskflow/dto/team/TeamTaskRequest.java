package com.taskflow.dto.team;

import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TeamTaskRequest(
    @NotBlank(message = "Team task title is required")
    @Size(min = 1, max = 200)
    String title,

    @Size(max = 5000)
    String description,

    Long assigneeId,
    TaskPriority priority,
    TaskStatus status,
    LocalDate dueDate
) {}
