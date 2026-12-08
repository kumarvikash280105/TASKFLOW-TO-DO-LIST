package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.habit.HabitDashboardResponse;
import com.taskflow.dto.habit.HabitRequest;
import com.taskflow.dto.habit.HabitResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.HabitService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/habits")
public class HabitController {

    private final HabitService habitService;

    public HabitController(HabitService habitService) {
        this.habitService = habitService;
    }

    @GetMapping
    public ResponseEntity<HabitDashboardResponse> getDashboard() {
        return ResponseEntity.ok(habitService.getDashboard(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping
    public ResponseEntity<HabitResponse> create(@Valid @RequestBody HabitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(habitService.create(SecurityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/starters")
    public ResponseEntity<List<HabitResponse>> seedStarters() {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(habitService.seedStarterHabits(SecurityUtils.getCurrentUserId()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<HabitResponse> update(@PathVariable Long id, @Valid @RequestBody HabitRequest request) {
        return ResponseEntity.ok(habitService.update(SecurityUtils.getCurrentUserId(), id, request));
    }

    @PostMapping("/{id}/toggle")
    public ResponseEntity<HabitResponse> toggle(
        @PathVariable Long id,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(habitService.toggle(SecurityUtils.getCurrentUserId(), id, date));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageResponse> delete(@PathVariable Long id) {
        habitService.delete(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Habit deleted."));
    }
}
