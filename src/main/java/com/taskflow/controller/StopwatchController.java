package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.pomodoro.PomodoroSessionRequest;
import com.taskflow.dto.pomodoro.PomodoroSessionResponse;
import com.taskflow.dto.pomodoro.StopwatchSummaryResponse;
import com.taskflow.entity.enums.PomodoroSessionType;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.PomodoroService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stopwatch")
public class StopwatchController {

    private final PomodoroService pomodoroService;

    public StopwatchController(PomodoroService pomodoroService) {
        this.pomodoroService = pomodoroService;
    }

    @GetMapping("/summary")
    public ResponseEntity<StopwatchSummaryResponse> summary() {
        return ResponseEntity.ok(pomodoroService.getStopwatchSummary(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/sessions")
    public ResponseEntity<PomodoroSessionResponse> record(@Valid @RequestBody PomodoroSessionRequest request) {
        PomodoroSessionRequest normalized = new PomodoroSessionRequest(
            request.taskId(),
            PomodoroSessionType.STOPWATCH,
            request.durationMinutes(),
            request.elapsedSeconds(),
            true
        );
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(pomodoroService.recordSession(SecurityUtils.getCurrentUserId(), normalized));
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<MessageResponse> deleteSession(@PathVariable Long id) {
        pomodoroService.deleteSession(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Stopwatch session deleted."));
    }

    @DeleteMapping("/sessions")
    public ResponseEntity<MessageResponse> clearSessions() {
        pomodoroService.clearStopwatchSessions(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(new MessageResponse("Stopwatch history reset."));
    }
}
