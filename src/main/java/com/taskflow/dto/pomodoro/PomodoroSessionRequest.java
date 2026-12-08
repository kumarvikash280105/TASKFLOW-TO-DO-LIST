package com.taskflow.dto.pomodoro;

import com.taskflow.entity.enums.PomodoroSessionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PomodoroSessionRequest(
    Long taskId,

    @NotNull(message = "Session type is required")
    PomodoroSessionType sessionType,

    @NotNull(message = "Duration is required")
    @Min(value = 0, message = "Duration cannot be negative")
    @Max(value = 1440, message = "Duration must not exceed 1440 minutes")
    Integer durationMinutes,

    @Min(value = 1, message = "Elapsed seconds must be at least 1")
    @Max(value = 86400, message = "Elapsed seconds must not exceed 24 hours")
    Integer elapsedSeconds,

    boolean completed
) {
    public PomodoroSessionRequest(Long taskId, PomodoroSessionType sessionType, Integer durationMinutes, boolean completed) {
        this(taskId, sessionType, durationMinutes, null, completed);
    }
}
