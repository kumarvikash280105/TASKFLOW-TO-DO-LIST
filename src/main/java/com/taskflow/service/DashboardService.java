package com.taskflow.service;

import com.taskflow.dto.dashboard.ActivityLogResponse;
import com.taskflow.dto.dashboard.DashboardSummaryResponse;
import com.taskflow.dto.task.TaskResponse;
import java.util.List;

public interface DashboardService {

    DashboardSummaryResponse getSummary(Long userId);

    List<TaskResponse> getTodayTasks(Long userId);

    List<TaskResponse> getUpcomingTasks(Long userId);

    List<ActivityLogResponse> getRecentActivities(Long userId);
}
