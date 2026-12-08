package com.taskflow.controller;

import com.taskflow.dto.calendar.CalendarFeedInfoResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.CalendarIntegrationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calendar")
public class CalendarIntegrationController {

    private static final MediaType TEXT_CALENDAR = MediaType.parseMediaType("text/calendar; charset=utf-8");

    private final CalendarIntegrationService calendarIntegrationService;

    public CalendarIntegrationController(CalendarIntegrationService calendarIntegrationService) {
        this.calendarIntegrationService = calendarIntegrationService;
    }

    @GetMapping("/export.ics")
    public ResponseEntity<String> exportAllTasks() {
        String ics = calendarIntegrationService.exportUserTasksIcs(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok()
            .contentType(TEXT_CALENDAR)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"taskflow-tasks.ics\"")
            .body(ics);
    }

    @GetMapping("/tasks/{id}.ics")
    public ResponseEntity<String> exportSingleTask(@PathVariable("id") Long taskId) {
        String ics = calendarIntegrationService.exportTaskIcs(SecurityUtils.getCurrentUserId(), taskId);
        return ResponseEntity.ok()
            .contentType(TEXT_CALENDAR)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"taskflow-task-" + taskId + ".ics\"")
            .body(ics);
    }

    @GetMapping("/feed/{token}.ics")
    public ResponseEntity<String> publicCalendarFeed(@PathVariable("token") String token) {
        String ics = calendarIntegrationService.exportFeedIcsByToken(token);
        return ResponseEntity.ok()
            .contentType(TEXT_CALENDAR)
            .header(HttpHeaders.CACHE_CONTROL, "no-cache, max-age=0")
            .body(ics);
    }

    @GetMapping("/feed-info")
    public ResponseEntity<CalendarFeedInfoResponse> getFeedInfo() {
        return ResponseEntity.ok(
            calendarIntegrationService.getFeedInfo(SecurityUtils.getCurrentUserId())
        );
    }

    @PostMapping("/feed-info/regenerate")
    public ResponseEntity<CalendarFeedInfoResponse> regenerateFeedToken() {
        return ResponseEntity.ok(
            calendarIntegrationService.regenerateFeedToken(SecurityUtils.getCurrentUserId())
        );
    }
}
