package com.taskflow.dto.pomodoro;

import java.util.List;

public record PomodoroSummaryResponse(
    long totalWorkSessions,
    long todayWorkSessions,
    long totalFocusMinutes,
    long todayFocusMinutes,
    List<PomodoroSessionResponse> recentSessions
) {}
