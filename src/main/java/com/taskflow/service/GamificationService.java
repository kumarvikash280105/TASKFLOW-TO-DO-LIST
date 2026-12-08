package com.taskflow.service;

import com.taskflow.dto.gamification.GamificationOverviewResponse;

public interface GamificationService {

    GamificationOverviewResponse getOverview(Long userId);
}
