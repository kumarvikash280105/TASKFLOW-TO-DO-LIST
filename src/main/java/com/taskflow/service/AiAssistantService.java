package com.taskflow.service;

import com.taskflow.dto.ai.StudyPlanRequest;
import com.taskflow.dto.ai.StudyPlanResponse;
import java.util.List;

public interface AiAssistantService {

    List<StudyPlanResponse> getUserPlans(Long userId);

    StudyPlanResponse generatePlan(Long userId, StudyPlanRequest request);

    StudyPlanResponse toggleItem(Long userId, Long planId, Long itemId);

    StudyPlanResponse syncPlanToTasks(Long userId, Long planId);

    void deletePlan(Long userId, Long planId);
}
