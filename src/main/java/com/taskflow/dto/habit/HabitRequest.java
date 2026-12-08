package com.taskflow.dto.habit;

import com.taskflow.entity.enums.HabitFrequency;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record HabitRequest(
    @NotBlank(message = "Habit name is required")
    @Size(min = 1, max = 120, message = "Habit name must not exceed 120 characters")
    String name,

    @Size(max = 300, message = "Description must not exceed 300 characters")
    String description,

    HabitFrequency frequency,

    @Min(value = 1, message = "Weekly target must be at least 1")
    @Max(value = 7, message = "Weekly target must not exceed 7")
    Integer targetPerWeek,

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a valid hex code")
    String color,

    @Size(max = 50)
    String icon
) {}
