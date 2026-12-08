package com.taskflow.dto.subtask;

import java.time.LocalDateTime;

public record SubtaskResponse(
    Long id,
    Long taskId,
    String title,
    boolean completed,
    Integer sortOrder,
    LocalDateTime createdAt
) {}
