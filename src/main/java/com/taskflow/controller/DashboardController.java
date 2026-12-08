package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.dashboard.ActivityLogResponse;
import com.taskflow.dto.dashboard.DashboardSummaryResponse;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.DashboardService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final ActivityLogService activityLogService;

    public DashboardController(DashboardService dashboardService, ActivityLogService activityLogService) {
        this.dashboardService = dashboardService;
        this.activityLogService = activityLogService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> summary() {
        return ResponseEntity.ok(dashboardService.getSummary(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/today")
    public ResponseEntity<List<TaskResponse>> today() {
        return ResponseEntity.ok(dashboardService.getTodayTasks(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/upcoming")
    public ResponseEntity<List<TaskResponse>> upcoming() {
        return ResponseEntity.ok(dashboardService.getUpcomingTasks(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/activities")
    public ResponseEntity<List<ActivityLogResponse>> activities() {
        return ResponseEntity.ok(dashboardService.getRecentActivities(SecurityUtils.getCurrentUserId()));
    }

    @DeleteMapping("/activities/{id}")
    public ResponseEntity<MessageResponse> deleteActivity(@PathVariable Long id) {
        activityLogService.deleteActivity(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Activity deleted."));
    }

    @DeleteMapping("/activities")
    public ResponseEntity<MessageResponse> clearActivities() {
        activityLogService.clearActivities(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(new MessageResponse("Recent activities cleared."));
    }
}
