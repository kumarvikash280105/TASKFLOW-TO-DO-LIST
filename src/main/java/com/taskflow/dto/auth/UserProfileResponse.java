package com.taskflow.dto.auth;

import java.time.LocalDateTime;

public record UserProfileResponse(
    Long id,
    String fullName,
    String username,
    String email,
    String bio,
    String timezone,
    LocalDateTime createdAt
) {}
