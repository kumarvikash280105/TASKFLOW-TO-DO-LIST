package com.taskflow.dto.goal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record DailyGoalRequest(
    @NotNull(message = "Target task count is required")
    @Min(value = 1, message = "Daily target must be at least 1 task")
    @Max(value = 100, message = "Daily target must not exceed 100 tasks")
    Integer targetCount,

    LocalDate goalDate
) {}
