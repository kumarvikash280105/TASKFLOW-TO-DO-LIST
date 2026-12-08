package com.taskflow.dto.team;

import jakarta.validation.constraints.NotBlank;

public record TeamInviteRequest(
    @NotBlank(message = "Username or email is required")
    String usernameOrEmail
) {}
