package com.taskflow.dto.team;

import java.time.LocalDateTime;

public record TeamCommentResponse(
    Long id,
    Long authorId,
    String authorName,
    String content,
    LocalDateTime createdAt
) {}
