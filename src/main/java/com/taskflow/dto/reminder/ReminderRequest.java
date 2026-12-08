package com.taskflow.dto.reminder;

import com.taskflow.entity.enums.ReminderType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record ReminderRequest(
    @NotNull(message = "Task ID is required")
    Long taskId,

    @NotNull(message = "Reminder date and time is required")
    LocalDateTime remindAt,

    ReminderType type,

    @Size(max = 500, message = "Reminder message must not exceed 500 characters")
    String message
) {}
