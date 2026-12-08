package com.taskflow.dto.habit;

import java.time.LocalDate;

public record HeatmapDayDto(
    LocalDate date,
    int habitsCompleted,
    int tasksCompleted,
    int totalCount,
    int level
) {}
