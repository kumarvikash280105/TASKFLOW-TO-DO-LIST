package com.taskflow.dto.ai;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudyPlanRequest(
    @NotBlank(message = "Please enter your learning or preparation goal")
    @Size(min = 4, max = 500)
    String goalPrompt,

    @Min(3)
    @Max(60)
    Integer durationDays,

    @Min(1)
    @Max(12)
    Integer dailyHours
) {}
