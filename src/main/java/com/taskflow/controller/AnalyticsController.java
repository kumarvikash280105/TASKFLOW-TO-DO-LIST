package com.taskflow.controller;

import com.taskflow.dto.analytics.AnalyticsOverviewResponse;
import com.taskflow.dto.analytics.AnalyticsSeriesPoint;
import com.taskflow.dto.analytics.CategoryBreakdownItem;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.AnalyticsService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AnalyticsOverviewResponse> overview() {
        return ResponseEntity.ok(analyticsService.getOverview(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/weekly")
    public ResponseEntity<List<AnalyticsSeriesPoint>> weekly() {
        return ResponseEntity.ok(analyticsService.getWeeklySeries(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/monthly")
    public ResponseEntity<List<AnalyticsSeriesPoint>> monthly() {
        return ResponseEntity.ok(analyticsService.getMonthlySeries(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryBreakdownItem>> categories() {
        return ResponseEntity.ok(analyticsService.getCategoryDistribution(SecurityUtils.getCurrentUserId()));
    }
}
