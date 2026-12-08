package com.taskflow.dto.team;

import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record TeamTaskResponse(
    Long id,
    String title,
    String description,
    TaskStatus status,
    TaskPriority priority,
    LocalDate dueDate,
    Long assigneeId,
    String assigneeName,
    String createdByName,
    LocalDateTime createdAt,
    List<TeamCommentResponse> comments
) {}
