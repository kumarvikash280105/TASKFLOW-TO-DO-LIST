package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.dto.template.TaskTemplateRequest;
import com.taskflow.dto.template.TaskTemplateResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.TaskTemplateService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/templates")
public class TaskTemplateController {

    private final TaskTemplateService templateService;

    public TaskTemplateController(TaskTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    public ResponseEntity<List<TaskTemplateResponse>> getAll() {
        return ResponseEntity.ok(templateService.getAll(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping
    public ResponseEntity<TaskTemplateResponse> create(@Valid @RequestBody TaskTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(templateService.create(SecurityUtils.getCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskTemplateResponse> update(
        @PathVariable Long id,
        @Valid @RequestBody TaskTemplateRequest request
    ) {
        return ResponseEntity.ok(templateService.update(SecurityUtils.getCurrentUserId(), id, request));
    }

    @PostMapping("/{id}/create-task")
    public ResponseEntity<TaskResponse> createTask(
        @PathVariable Long id,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(templateService.createTaskFromTemplate(SecurityUtils.getCurrentUserId(), id, dueDate));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageResponse> delete(@PathVariable Long id) {
        templateService.delete(SecurityUtils.getCurrentUserId(), id);
        return ResponseEntity.ok(new MessageResponse("Template deleted."));
    }
}
