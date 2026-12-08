package com.taskflow.dto.task;

import com.taskflow.entity.enums.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskStatusUpdateRequest(
    @NotNull(message = "Status is required")
    TaskStatus status
) {}
