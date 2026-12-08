package com.taskflow.controller;

import com.taskflow.dto.auth.UserProfileResponse;
import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.common.PagedResponse;
import com.taskflow.dto.task.TaskReorderRequest;
import com.taskflow.dto.task.TaskRequest;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.dto.task.TaskStatusUpdateRequest;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.ExportService;
import com.taskflow.service.TaskService;
import com.taskflow.service.UserProfileService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final ExportService exportService;
    private final UserProfileService userProfileService;

    public TaskController(
        TaskService taskService,
        ExportService exportService,
        UserProfileService userProfileService
    ) {
        this.taskService = taskService;
        this.exportService = exportService;
        this.userProfileService = userProfileService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<TaskResponse>> listTasks(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String title,
        @RequestParam(required = false) TaskStatus status,
        @RequestParam(required = false) TaskPriority priority,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Boolean overdueOnly,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
        @RequestParam(required = false) Boolean noDueDate,
        @RequestParam(required = false) Integer recentDays,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestParam(defaultValue = "createdAt") String sortBy,
        @RequestParam(defaultValue = "desc") String sortDir
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(taskService.searchTasks(
            userId, search, title, status, priority, categoryId,
            overdueOnly, dueDate, dueFrom, dueTo, noDueDate, recentDays,
            page, size, sortBy, sortDir
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.getById(SecurityUtils.getCurrentUserId(), id));
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(@Valid @RequestBody TaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(taskService.create(SecurityUtils.getCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> updateTask(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.ok(taskService.update(SecurityUtils.getCurrentUserId(), id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<TaskResponse> updateStatus(
        @PathVariable Long id,
        @Valid @RequestBody TaskStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(taskService.updateStatus(SecurityUtils.getCurrentUserId(), id, request.status()));
    }

    @PatchMapping("/{id}/reschedule")
    public ResponseEntity<TaskResponse> rescheduleTask(
        @PathVariable Long id,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate
    ) {
        return ResponseEntity.ok(taskService.reschedule(SecurityUtils.getCurrentUserId(), id, dueDate));
    }

    @PostMapping("/{id}/skip-occurrence")
    public ResponseEntity<TaskResponse> skipOccurrence(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.skipOccurrence(SecurityUtils.getCurrentUserId(), id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageResponse> deleteTask(@PathVariable Long id) {
        taskService.delete(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Task deleted successfully."));
    }

    @PutMapping("/reorder")
    public ResponseEntity<MessageResponse> reorderTasks(@Valid @RequestBody TaskReorderRequest request) {
        taskService.reorder(SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(new MessageResponse("Task order updated."));
    }

    @GetMapping("/today")
    public ResponseEntity<List<TaskResponse>> todayTasks() {
        return ResponseEntity.ok(taskService.getTodayTasks(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/upcoming")
    public ResponseEntity<List<TaskResponse>> upcomingTasks(@RequestParam(defaultValue = "14") int days) {
        return ResponseEntity.ok(taskService.getUpcomingTasks(SecurityUtils.getCurrentUserId(), days));
    }

    @GetMapping("/calendar")
    public ResponseEntity<List<TaskResponse>> calendarTasks(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ResponseEntity.ok(taskService.getCalendarTasks(SecurityUtils.getCurrentUserId(), startDate, endDate));
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String title,
        @RequestParam(required = false) TaskStatus status,
        @RequestParam(required = false) TaskPriority priority,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Boolean overdueOnly,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
        @RequestParam(required = false) Boolean noDueDate,
        @RequestParam(required = false) Integer recentDays
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        UserProfileResponse profile = userProfileService.getProfile(userId);
        List<TaskResponse> tasks = taskService.getAllTasksForExport(
            userId, search, title, status, priority, categoryId,
            overdueOnly, dueDate, dueFrom, dueTo, noDueDate, recentDays
        );
        byte[] bytes = exportService.exportTasksToPdf(profile.fullName(), tasks);

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=taskflow-tasks.pdf")
            .contentType(MediaType.APPLICATION_PDF)
            .body(bytes);
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String title,
        @RequestParam(required = false) TaskStatus status,
        @RequestParam(required = false) TaskPriority priority,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Boolean overdueOnly,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
        @RequestParam(required = false) Boolean noDueDate,
        @RequestParam(required = false) Integer recentDays
    ) {
        Long userId = SecurityUtils.getCurrentUserId();
        List<TaskResponse> tasks = taskService.getAllTasksForExport(
            userId, search, title, status, priority, categoryId,
            overdueOnly, dueDate, dueFrom, dueTo, noDueDate, recentDays
        );
        byte[] bytes = exportService.exportTasksToExcel(tasks);

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=taskflow-tasks.xlsx")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(bytes);
    }
}
