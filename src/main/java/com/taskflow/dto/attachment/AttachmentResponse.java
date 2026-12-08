package com.taskflow.dto.attachment;

import java.time.LocalDateTime;

public record AttachmentResponse(
    Long id,
    Long taskId,
    String originalFilename,
    String contentType,
    long fileSize,
    LocalDateTime createdAt
) {}
