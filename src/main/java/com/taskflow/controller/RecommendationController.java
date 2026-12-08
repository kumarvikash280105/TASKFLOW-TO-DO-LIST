package com.taskflow.controller;

import com.taskflow.dto.recommendation.SmartRecommendationResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.SmartRecommendationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final SmartRecommendationService recommendationService;

    public RecommendationController(SmartRecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public ResponseEntity<SmartRecommendationResponse> getRecommendations() {
        return ResponseEntity.ok(recommendationService.getRecommendations(SecurityUtils.getCurrentUserId()));
    }
}
