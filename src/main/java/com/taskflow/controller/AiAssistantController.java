package com.taskflow.controller;

import com.taskflow.dto.ai.StudyPlanRequest;
import com.taskflow.dto.ai.StudyPlanResponse;
import com.taskflow.dto.common.MessageResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.AiAssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai/plans")
@Tag(name = "AI Productivity Assistant", description = "Generate day-by-day study & interview prep plans and sync them into tasks")
public class AiAssistantController {

    private final AiAssistantService aiAssistantService;

    public AiAssistantController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    @GetMapping
    @Operation(summary = "List user's generated study & prep plans")
    public ResponseEntity<List<StudyPlanResponse>> getPlans() {
        return ResponseEntity.ok(aiAssistantService.getUserPlans(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/generate")
    @Operation(summary = "Generate a structured daily study/preparation plan from a goal prompt")
    public ResponseEntity<StudyPlanResponse> generatePlan(@Valid @RequestBody StudyPlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(aiAssistantService.generatePlan(SecurityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/{planId}/items/{itemId}/toggle")
    @Operation(summary = "Toggle completion state for a study plan day item")
    public ResponseEntity<StudyPlanResponse> toggleItem(
        @PathVariable Long planId,
        @PathVariable Long itemId
    ) {
        return ResponseEntity.ok(aiAssistantService.toggleItem(SecurityUtils.getCurrentUserId(), planId, itemId));
    }

    @PostMapping("/{planId}/sync-tasks")
    @Operation(summary = "Create TaskFlow tasks from unsynced study plan schedule items")
    public ResponseEntity<StudyPlanResponse> syncPlanToTasks(@PathVariable Long planId) {
        return ResponseEntity.ok(aiAssistantService.syncPlanToTasks(SecurityUtils.getCurrentUserId(), planId));
    }

    @DeleteMapping("/{planId}")
    @Operation(summary = "Delete a study plan")
    public ResponseEntity<MessageResponse> deletePlan(@PathVariable Long planId) {
        aiAssistantService.deletePlan(SecurityUtils.getCurrentUserId(), planId);
        return ResponseEntity.ok(new MessageResponse("Study plan deleted."));
    }
}
