package com.taskflow.dto.recommendation;

import java.time.LocalDate;

public record OverloadedDayItem(
    LocalDate date,
    int taskCount,
    int dailyTarget,
    String message
) {}
