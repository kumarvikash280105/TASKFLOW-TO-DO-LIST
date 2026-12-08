package com.taskflow.dto.team;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TeamCommentRequest(
    @NotBlank(message = "Comment cannot be empty")
    @Size(min = 1, max = 2000)
    String content
) {}
