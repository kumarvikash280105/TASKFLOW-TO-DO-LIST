package com.taskflow.service;

import com.taskflow.dto.pomodoro.PomodoroSessionRequest;
import com.taskflow.dto.pomodoro.PomodoroSessionResponse;
import com.taskflow.dto.pomodoro.PomodoroSummaryResponse;
import com.taskflow.dto.pomodoro.StopwatchSummaryResponse;

public interface PomodoroService {

    PomodoroSummaryResponse getSummary(Long userId);

    StopwatchSummaryResponse getStopwatchSummary(Long userId);

    PomodoroSessionResponse recordSession(Long userId, PomodoroSessionRequest request);

    void deleteSession(Long userId, Long sessionId);

    void clearSessions(Long userId);

    void clearStopwatchSessions(Long userId);
}
