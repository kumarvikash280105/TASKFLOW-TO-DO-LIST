package com.taskflow.dto.ai;

import java.time.LocalDate;

public record StudyPlanItemResponse(
    Long id,
    int dayNumber,
    LocalDate targetDate,
    String topic,
    String dailyTask,
    int focusMinutes,
    boolean completed,
    Long syncedTaskId
) {}
