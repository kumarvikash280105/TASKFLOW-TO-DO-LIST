package com.taskflow.service.impl;

import com.taskflow.dto.reminder.ReminderRequest;
import com.taskflow.dto.reminder.ReminderResponse;
import com.taskflow.entity.*;
import com.taskflow.entity.enums.NotificationType;
import com.taskflow.entity.enums.ReminderType;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.notification.EmailNotificationService;
import com.taskflow.repository.*;
import com.taskflow.service.ReminderService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReminderServiceImpl implements ReminderService {

    private static final List<TaskStatus> CLOSED_STATUSES = List.of(TaskStatus.COMPLETED, TaskStatus.CANCELLED);

    private final ReminderRepository reminderRepository;
    private final TaskRepository taskRepository;
    private final NotificationRepository notificationRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final EmailNotificationService emailNotificationService;

    public ReminderServiceImpl(
        ReminderRepository reminderRepository,
        TaskRepository taskRepository,
        NotificationRepository notificationRepository,
        UserPreferenceRepository preferenceRepository,
        EmailNotificationService emailNotificationService
    ) {
        this.reminderRepository = reminderRepository;
        this.taskRepository = taskRepository;
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.emailNotificationService = emailNotificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReminderResponse> getUserReminders(Long userId) {
        return reminderRepository.findByUserIdOrderByRemindAtAsc(userId).stream()
            .map(TaskFlowMapper::toReminderResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReminderResponse> getTaskReminders(Long userId, Long taskId) {
        taskRepository.findByIdAndUserId(taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        return reminderRepository.findByTaskIdAndUserIdOrderByRemindAtAsc(taskId, userId).stream()
            .map(TaskFlowMapper::toReminderResponse)
            .toList();
    }

    @Override
    @Transactional
    public ReminderResponse create(Long userId, ReminderRequest request) {
        Task task = taskRepository.findByIdAndUserId(request.taskId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found."));

        Reminder reminder = new Reminder();
        reminder.setTask(task);
        reminder.setUser(task.getUser());
        reminder.setRemindAt(request.remindAt());
        reminder.setType(request.type() != null ? request.type() : ReminderType.CUSTOM);
        reminder.setMessage(
            request.message() != null && !request.message().isBlank()
                ? request.message().trim()
                : "Reminder: " + task.getTitle()
        );
        return TaskFlowMapper.toReminderResponse(reminderRepository.save(reminder));
    }

    @Override
    @Transactional
    public void delete(Long userId, Long reminderId) {
        Reminder reminder = reminderRepository.findByIdAndUserId(reminderId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Reminder not found."));
        reminderRepository.delete(reminder);
    }

    @Override
    @Transactional
    public int processScheduledReminders() {
        int dispatched = 0;
        LocalDateTime now = LocalDateTime.now();

        List<Reminder> dueReminders = reminderRepository.findDuePendingReminders(now);
        for (Reminder r : dueReminders) {
            Task task = r.getTask();
            User user = r.getUser();
            if (CLOSED_STATUSES.contains(task.getStatus())) {
                r.setSent(true);
                r.setSentAt(now);
                reminderRepository.save(r);
                continue;
            }

            UserPreference pref = preferenceRepository.findByUserId(user.getId()).orElse(null);
            boolean inAppEnabled = pref == null || pref.isInAppRemindersEnabled();
            boolean emailEnabled = pref != null && pref.isEmailRemindersEnabled();

            String dedupKey = "reminder-" + r.getId();
            if (inAppEnabled && !notificationRepository.existsByUserIdAndDedupKey(user.getId(), dedupKey)) {
                createNotification(
                    user,
                    task.getId(),
                    "Task Reminder: " + task.getTitle(),
                    r.getMessage() != null ? r.getMessage() : "Scheduled reminder for '" + task.getTitle() + "'",
                    NotificationType.REMINDER,
                    dedupKey
                );
                dispatched++;
            }

            if (emailEnabled) {
                boolean sent = emailNotificationService.sendEmail(
                    user.getEmail(),
                    "TaskFlow Reminder: " + task.getTitle(),
                    "Hello " + user.getFullName() + ",\n\nReminder for your task: " + task.getTitle()
                        + (task.getDueDate() != null ? "\nDue Date: " + task.getDueDate() : "")
                );
                r.setEmailSent(sent);
            }

            r.setSent(true);
            r.setSentAt(now);
            reminderRepository.save(r);
        }

        LocalDate today = LocalDate.now();
        List<Task> approaching = taskRepository.findAllApproachingDeadlineTasks(today, today.plusDays(1), CLOSED_STATUSES);
        for (Task task : approaching) {
            User user = task.getUser();
            String dedupKey = "deadline-" + task.getId() + "-" + task.getDueDate();
            if (!notificationRepository.existsByUserIdAndDedupKey(user.getId(), dedupKey)) {
                String when = task.getDueDate().equals(today) ? "today" : "tomorrow";
                createNotification(
                    user,
                    task.getId(),
                    "Upcoming Deadline",
                    "'" + task.getTitle() + "' is due " + when + ".",
                    NotificationType.REMINDER,
                    dedupKey
                );
                dispatched++;
            }
        }

        List<Task> overdueTasks = taskRepository.findAllOverdueTasks(today, CLOSED_STATUSES);
        for (Task task : overdueTasks) {
            User user = task.getUser();
            String dedupKey = "overdue-" + task.getId() + "-" + today;
            if (!notificationRepository.existsByUserIdAndDedupKey(user.getId(), dedupKey)) {
                createNotification(
                    user,
                    task.getId(),
                    "Overdue Task",
                    "'" + task.getTitle() + "' was due on " + task.getDueDate() + ".",
                    NotificationType.OVERDUE,
                    dedupKey
                );
                dispatched++;
            }
        }

        return dispatched;
    }

    private void createNotification(
        User user,
        Long taskId,
        String title,
        String message,
        NotificationType type,
        String dedupKey
    ) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTaskId(taskId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setDedupKey(dedupKey);
        notificationRepository.save(notification);
    }
}
