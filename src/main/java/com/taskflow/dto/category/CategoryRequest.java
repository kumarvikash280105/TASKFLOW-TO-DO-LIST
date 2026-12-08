package com.taskflow.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
    @NotBlank(message = "Category name is required")
    @Size(min = 1, max = 60, message = "Category name must not exceed 60 characters")
    String name,

    @NotBlank(message = "Color is required")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a valid hex code like #6366f1")
    String color,

    @NotBlank(message = "Icon is required")
    @Size(max = 50, message = "Icon class must not exceed 50 characters")
    String icon,

    @Size(max = 255, message = "Description must not exceed 255 characters")
    String description
) {}
