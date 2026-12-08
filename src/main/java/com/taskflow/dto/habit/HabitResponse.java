package com.taskflow.dto.habit;

import com.taskflow.entity.enums.HabitFrequency;
import java.time.LocalDate;
import java.util.List;

public record HabitResponse(
    Long id,
    String name,
    String description,
    HabitFrequency frequency,
    int targetPerWeek,
    String color,
    String icon,
    boolean completedToday,
    int weeklyCompletedDays,
    int weeklyProgressPercent,
    int monthlyCompletedDays,
    int monthlyProgressPercent,
    int currentStreak,
    int longestStreak,
    List<LocalDate> recentCompletedDates
) {}
