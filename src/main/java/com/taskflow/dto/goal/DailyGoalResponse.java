package com.taskflow.dto.goal;

import java.time.LocalDate;

public record DailyGoalResponse(
    Long id,
    LocalDate goalDate,
    int targetCount,
    int completedCount,
    int progressPercentage,
    boolean achieved,
    String statusMessage
) {}
