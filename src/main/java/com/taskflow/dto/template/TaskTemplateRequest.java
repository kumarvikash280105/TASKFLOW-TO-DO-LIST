package com.taskflow.dto.template;

import com.taskflow.entity.enums.RecurrenceType;
import com.taskflow.entity.enums.TaskPriority;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record TaskTemplateRequest(
    @NotBlank(message = "Template name is required")
    @Size(min = 1, max = 120)
    String name,

    @NotBlank(message = "Task title is required")
    @Size(min = 1, max = 200)
    String title,

    @Size(max = 5000)
    String description,

    Long categoryId,
    TaskPriority priority,
    RecurrenceType recurrenceType,

    @Min(1)
    @Max(365)
    Integer recurrenceInterval,

    @Size(max = 5000)
    String notes,

    List<String> defaultSubtasks
) {}
