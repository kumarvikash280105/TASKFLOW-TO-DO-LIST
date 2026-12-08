package com.taskflow.service;

import com.taskflow.dto.reminder.ReminderRequest;
import com.taskflow.dto.reminder.ReminderResponse;
import java.util.List;

public interface ReminderService {

    List<ReminderResponse> getUserReminders(Long userId);

    List<ReminderResponse> getTaskReminders(Long userId, Long taskId);

    ReminderResponse create(Long userId, ReminderRequest request);

    void delete(Long userId, Long reminderId);

    int processScheduledReminders();
}
