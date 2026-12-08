package com.taskflow.dto.pomodoro;

import com.taskflow.entity.enums.PomodoroSessionType;
import java.time.LocalDateTime;

public record PomodoroSessionResponse(
    Long id,
    Long taskId,
    String taskTitle,
    PomodoroSessionType sessionType,
    int durationMinutes,
    Integer elapsedSeconds,
    boolean completed,
    LocalDateTime startedAt,
    LocalDateTime endedAt
) {}
