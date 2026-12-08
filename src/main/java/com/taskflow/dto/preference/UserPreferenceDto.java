package com.taskflow.dto.preference;

import com.taskflow.entity.enums.ThemeMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UserPreferenceDto(
    @NotNull(message = "Theme is required")
    ThemeMode theme,

    @NotNull
    @Min(value = 1, message = "Daily goal must be at least 1")
    @Max(value = 100, message = "Daily goal must not exceed 100")
    Integer defaultDailyGoal,

    @NotNull
    @Min(value = 1, message = "Work duration must be at least 1 minute")
    @Max(value = 120, message = "Work duration must not exceed 120 minutes")
    Integer pomodoroWorkMinutes,

    @NotNull
    @Min(value = 1, message = "Short break must be at least 1 minute")
    @Max(value = 60, message = "Short break must not exceed 60 minutes")
    Integer pomodoroShortBreakMinutes,

    @NotNull
    @Min(value = 1, message = "Long break must be at least 1 minute")
    @Max(value = 90, message = "Long break must not exceed 90 minutes")
    Integer pomodoroLongBreakMinutes,

    boolean emailRemindersEnabled,
    boolean inAppRemindersEnabled,
    boolean motivationalQuotesEnabled,

    @NotBlank(message = "Default view is required")
    String defaultView
) {}
