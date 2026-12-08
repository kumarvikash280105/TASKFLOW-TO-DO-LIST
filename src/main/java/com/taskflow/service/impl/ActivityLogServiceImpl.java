package com.taskflow.service.impl;

import com.taskflow.entity.ActivityLog;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.ActivityAction;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.ActivityLogRepository;
import com.taskflow.service.ActivityLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityLogServiceImpl implements ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogServiceImpl(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Override
    @Transactional
    public void log(User user, Long taskId, ActivityAction action, String entityType, String description) {
        ActivityLog entry = new ActivityLog();
        entry.setUser(user);
        entry.setTaskId(taskId);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setDescription(description.length() > 300 ? description.substring(0, 297) + "..." : description);
        activityLogRepository.save(entry);
    }

    @Override
    @Transactional
    public void deleteActivity(Long userId, Long activityId) {
        ActivityLog entry = activityLogRepository.findByIdAndUserId(activityId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Activity log entry not found."));
        activityLogRepository.delete(entry);
    }

    @Override
    @Transactional
    public void clearActivities(Long userId) {
        activityLogRepository.deleteByUserId(userId);
    }
}
