package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.pomodoro.PomodoroSessionRequest;
import com.taskflow.dto.pomodoro.PomodoroSessionResponse;
import com.taskflow.dto.pomodoro.PomodoroSummaryResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.PomodoroService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pomodoro")
public class PomodoroController {

    private final PomodoroService pomodoroService;

    public PomodoroController(PomodoroService pomodoroService) {
        this.pomodoroService = pomodoroService;
    }

    @GetMapping("/summary")
    public ResponseEntity<PomodoroSummaryResponse> summary() {
        return ResponseEntity.ok(pomodoroService.getSummary(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/sessions")
    public ResponseEntity<PomodoroSessionResponse> record(@Valid @RequestBody PomodoroSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(pomodoroService.recordSession(SecurityUtils.getCurrentUserId(), request));
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<MessageResponse> deleteSession(@PathVariable Long id) {
        pomodoroService.deleteSession(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Focus session deleted."));
    }

    @DeleteMapping("/sessions")
    public ResponseEntity<MessageResponse> clearSessions() {
        pomodoroService.clearSessions(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(new MessageResponse("Focus session history reset."));
    }
}
