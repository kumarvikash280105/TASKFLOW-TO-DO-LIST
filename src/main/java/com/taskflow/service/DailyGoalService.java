package com.taskflow.service;

import com.taskflow.dto.goal.DailyGoalRequest;
import com.taskflow.dto.goal.DailyGoalResponse;
import java.util.List;

public interface DailyGoalService {

    DailyGoalResponse getTodayGoal(Long userId);

    DailyGoalResponse upsertGoal(Long userId, DailyGoalRequest request);

    List<DailyGoalResponse> getGoalHistory(Long userId);

    void syncTodayGoalProgress(Long userId);

    int calculateStreakDays(Long userId);
}
