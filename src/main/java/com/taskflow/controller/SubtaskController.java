package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.subtask.SubtaskRequest;
import com.taskflow.dto.subtask.SubtaskResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.SubtaskService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks/{taskId}/subtasks")
public class SubtaskController {

    private final SubtaskService subtaskService;

    public SubtaskController(SubtaskService subtaskService) {
        this.subtaskService = subtaskService;
    }

    @GetMapping
    public ResponseEntity<List<SubtaskResponse>> list(@PathVariable Long taskId) {
        return ResponseEntity.ok(subtaskService.getForTask(SecurityUtils.getCurrentUserId(), taskId));
    }

    @PostMapping
    public ResponseEntity<SubtaskResponse> create(
        @PathVariable Long taskId,
        @Valid @RequestBody SubtaskRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(subtaskService.create(SecurityUtils.getCurrentUserId(), taskId, request));
    }

    @PutMapping("/{subtaskId}")
    public ResponseEntity<SubtaskResponse> update(
        @PathVariable Long taskId,
        @PathVariable Long subtaskId,
        @Valid @RequestBody SubtaskRequest request
    ) {
        return ResponseEntity.ok(subtaskService.update(SecurityUtils.getCurrentUserId(), taskId, subtaskId, request));
    }

    @PatchMapping("/{subtaskId}/toggle")
    public ResponseEntity<SubtaskResponse> toggle(@PathVariable Long taskId, @PathVariable Long subtaskId) {
        return ResponseEntity.ok(subtaskService.toggle(SecurityUtils.getCurrentUserId(), taskId, subtaskId));
    }

    @DeleteMapping("/{subtaskId}")
    public ResponseEntity<MessageResponse> delete(@PathVariable Long taskId, @PathVariable Long subtaskId) {
        subtaskService.delete(SecurityUtils.getCurrentUserId(), taskId, subtaskId);
        return ResponseEntity.ok(new MessageResponse("Subtask deleted."));
    }
}
