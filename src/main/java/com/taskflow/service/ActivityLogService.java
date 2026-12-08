package com.taskflow.service;

import com.taskflow.entity.User;
import com.taskflow.entity.enums.ActivityAction;

public interface ActivityLogService {

    void log(User user, Long taskId, ActivityAction action, String entityType, String description);

    void deleteActivity(Long userId, Long activityId);

    void clearActivities(Long userId);
}
