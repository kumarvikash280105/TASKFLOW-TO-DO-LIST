package com.taskflow.dto.dashboard;

import com.taskflow.entity.enums.ActivityAction;
import java.time.LocalDateTime;

public record ActivityLogResponse(
    Long id,
    Long taskId,
    ActivityAction action,
    String entityType,
    String description,
    LocalDateTime createdAt
) {}
