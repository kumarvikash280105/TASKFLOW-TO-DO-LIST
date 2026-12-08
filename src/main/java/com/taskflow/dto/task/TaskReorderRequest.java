package com.taskflow.dto.task;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record TaskReorderRequest(
    @NotEmpty(message = "Task IDs list cannot be empty")
    List<Long> orderedTaskIds
) {}
