package com.taskflow.dto.subtask;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubtaskRequest(
    @NotBlank(message = "Subtask title is required")
    @Size(min = 1, max = 200, message = "Subtask title must not exceed 200 characters")
    String title,

    Boolean completed,
    Integer sortOrder
) {}
