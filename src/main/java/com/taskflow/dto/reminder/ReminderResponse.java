package com.taskflow.dto.reminder;

import com.taskflow.entity.enums.ReminderType;
import java.time.LocalDateTime;

public record ReminderResponse(
    Long id,
    Long taskId,
    String taskTitle,
    LocalDateTime remindAt,
    ReminderType type,
    boolean sent,
    LocalDateTime sentAt,
    boolean emailSent,
    String message,
    LocalDateTime createdAt
) {}
