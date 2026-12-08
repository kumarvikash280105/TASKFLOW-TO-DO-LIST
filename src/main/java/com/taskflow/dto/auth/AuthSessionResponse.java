package com.taskflow.dto.auth;

public record AuthSessionResponse(
    boolean authenticated,
    UserProfileResponse user
) {}
