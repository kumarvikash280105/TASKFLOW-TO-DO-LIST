package com.taskflow.controller;

import com.taskflow.dto.gamification.GamificationOverviewResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.GamificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gamification")
@Tag(name = "Gamification", description = "XP levels, achievement badges, streaks, and weekly challenges")
public class GamificationController {

    private final GamificationService gamificationService;

    public GamificationController(GamificationService gamificationService) {
        this.gamificationService = gamificationService;
    }

    @GetMapping
    @Operation(summary = "Evaluate and retrieve user's XP, level, achievement badges, and weekly challenges")
    public ResponseEntity<GamificationOverviewResponse> getOverview() {
        return ResponseEntity.ok(gamificationService.getOverview(SecurityUtils.getCurrentUserId()));
    }
}
