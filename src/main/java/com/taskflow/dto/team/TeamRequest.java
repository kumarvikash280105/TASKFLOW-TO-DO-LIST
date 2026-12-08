package com.taskflow.dto.team;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TeamRequest(
    @NotBlank(message = "Team name is required")
    @Size(min = 2, max = 120)
    String name,

    @Size(max = 400)
    String description
) {}
