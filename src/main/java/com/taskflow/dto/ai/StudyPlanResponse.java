package com.taskflow.dto.ai;

import java.time.LocalDateTime;
import java.util.List;

public record StudyPlanResponse(
    Long id,
    String goalPrompt,
    String title,
    String topic,
    int durationDays,
    int dailyHours,
    int completedCount,
    int totalItems,
    int progressPercent,
    LocalDateTime createdAt,
    List<StudyPlanItemResponse> items
) {}
