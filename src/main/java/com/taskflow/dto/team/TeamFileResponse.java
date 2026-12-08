package com.taskflow.dto.team;

import java.time.LocalDateTime;

public record TeamFileResponse(
    Long id,
    String originalFilename,
    String contentType,
    long fileSize,
    String uploadedByName,
    LocalDateTime createdAt
) {}
