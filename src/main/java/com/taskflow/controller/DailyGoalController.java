package com.taskflow.controller;

import com.taskflow.dto.goal.DailyGoalRequest;
import com.taskflow.dto.goal.DailyGoalResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.DailyGoalService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/goals")
public class DailyGoalController {

    private final DailyGoalService dailyGoalService;

    public DailyGoalController(DailyGoalService dailyGoalService) {
        this.dailyGoalService = dailyGoalService;
    }

    @GetMapping("/today")
    public ResponseEntity<DailyGoalResponse> today() {
        return ResponseEntity.ok(dailyGoalService.getTodayGoal(SecurityUtils.getCurrentUserId()));
    }

    @PutMapping("/today")
    public ResponseEntity<DailyGoalResponse> upsert(@Valid @RequestBody DailyGoalRequest request) {
        return ResponseEntity.ok(dailyGoalService.upsertGoal(SecurityUtils.getCurrentUserId(), request));
    }

    @GetMapping("/history")
    public ResponseEntity<List<DailyGoalResponse>> history() {
        return ResponseEntity.ok(dailyGoalService.getGoalHistory(SecurityUtils.getCurrentUserId()));
    }
}
