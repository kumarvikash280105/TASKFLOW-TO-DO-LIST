package com.taskflow.dto.notification;

import com.taskflow.entity.enums.NotificationType;
import java.time.LocalDateTime;

public record NotificationResponse(
    Long id,
    Long taskId,
    String title,
    String message,
    NotificationType type,
    boolean read,
    LocalDateTime readAt,
    LocalDateTime createdAt
) {}
