package com.taskflow.service;

import com.taskflow.dto.recommendation.SmartRecommendationResponse;

public interface SmartRecommendationService {

    SmartRecommendationResponse getRecommendations(Long userId);
}
