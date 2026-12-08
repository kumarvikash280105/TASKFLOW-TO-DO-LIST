package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.reminder.ReminderRequest;
import com.taskflow.dto.reminder.ReminderResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.ReminderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @GetMapping
    public ResponseEntity<List<ReminderResponse>> list(@RequestParam(required = false) Long taskId) {
        Long userId = SecurityUtils.getCurrentUserId();
        List<ReminderResponse> items = taskId != null
            ? reminderService.getTaskReminders(userId, taskId)
            : reminderService.getUserReminders(userId);
        return ResponseEntity.ok(items);
    }

    @PostMapping
    public ResponseEntity<ReminderResponse> create(@Valid @RequestBody ReminderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(reminderService.create(SecurityUtils.getCurrentUserId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageResponse> delete(@PathVariable Long id) {
        reminderService.delete(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Reminder removed."));
    }
}
