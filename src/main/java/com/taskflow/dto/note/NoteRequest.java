package com.taskflow.dto.note;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record NoteRequest(
    @NotBlank(message = "Note title is required")
    @Size(min = 1, max = 200, message = "Note title must not exceed 200 characters")
    String title,

    @Size(max = 10000, message = "Note content must not exceed 10000 characters")
    String content,

    Boolean pinned,

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a valid hex code")
    String color,

    Long taskId
) {}
