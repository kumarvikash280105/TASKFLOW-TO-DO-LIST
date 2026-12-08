package com.taskflow.dto.note;

import java.time.LocalDateTime;

public record NoteResponse(
    Long id,
    String title,
    String content,
    boolean pinned,
    String color,
    Long taskId,
    String taskTitle,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
