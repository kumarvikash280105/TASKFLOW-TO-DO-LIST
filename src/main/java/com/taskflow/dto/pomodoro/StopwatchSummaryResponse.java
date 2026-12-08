package com.taskflow.dto.pomodoro;

import java.util.List;

public record StopwatchSummaryResponse(
    long totalSessions,
    long todaySessions,
    long totalSeconds,
    long todaySeconds,
    List<PomodoroSessionResponse> recentSessions
) {}
