package com.taskflow.mapper;

import com.taskflow.dto.attachment.AttachmentResponse;
import com.taskflow.dto.category.CategoryResponse;
import com.taskflow.dto.dashboard.ActivityLogResponse;
import com.taskflow.dto.goal.DailyGoalResponse;
import com.taskflow.dto.note.NoteResponse;
import com.taskflow.dto.notification.NotificationResponse;
import com.taskflow.dto.pomodoro.PomodoroSessionResponse;
import com.taskflow.dto.reminder.ReminderResponse;
import com.taskflow.dto.subtask.SubtaskResponse;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.entity.*;
import com.taskflow.entity.enums.TaskStatus;
import java.time.LocalDate;
import java.util.List;

public final class TaskFlowMapper {

    private TaskFlowMapper() {
    }

    public static CategoryResponse toCategoryResponse(Category c, long taskCount, long completedCount) {
        return new CategoryResponse(
            c.getId(),
            c.getName(),
            c.getColor(),
            c.getIcon(),
            c.getDescription(),
            taskCount,
            completedCount,
            c.getCreatedAt()
        );
    }

    public static SubtaskResponse toSubtaskResponse(Subtask s) {
        return new SubtaskResponse(
            s.getId(),
            s.getTask().getId(),
            s.getTitle(),
            s.isCompleted(),
            s.getSortOrder(),
            s.getCreatedAt()
        );
    }

    public static TaskResponse toTaskResponse(Task t, List<Subtask> subtasks, long attachmentCount) {
        int total = subtasks.size();
        int done = (int) subtasks.stream().filter(Subtask::isCompleted).count();
        int pct = total == 0 ? (t.getStatus() == TaskStatus.COMPLETED ? 100 : 0) : (int) Math.round((done * 100.0) / total);
        boolean overdue = t.getDueDate() != null
            && t.getDueDate().isBefore(LocalDate.now())
            && t.getStatus() != TaskStatus.COMPLETED
            && t.getStatus() != TaskStatus.CANCELLED;

        Category cat = t.getCategory();
        return new TaskResponse(
            t.getId(),
            t.getTitle(),
            t.getDescription(),
            cat != null ? cat.getId() : null,
            cat != null ? cat.getName() : null,
            cat != null ? cat.getColor() : null,
            cat != null ? cat.getIcon() : null,
            t.getPriority(),
            t.getStatus(),
            t.getStartDate(),
            t.getDueDate(),
            t.getDueTime(),
            t.getReminderAt(),
            t.getNotes(),
            t.getRecurrenceType(),
            t.getRecurrenceInterval(),
            t.getRecurrenceEndDate(),
            t.getSortOrder(),
            t.getCompletedAt(),
            overdue,
            total,
            done,
            pct,
            subtasks.stream().map(TaskFlowMapper::toSubtaskResponse).toList(),
            attachmentCount,
            t.getCreatedAt(),
            t.getUpdatedAt()
        );
    }

    public static NoteResponse toNoteResponse(Note n) {
        Task t = n.getTask();
        return new NoteResponse(
            n.getId(),
            n.getTitle(),
            n.getContent(),
            n.isPinned(),
            n.getColor(),
            t != null ? t.getId() : null,
            t != null ? t.getTitle() : null,
            n.getCreatedAt(),
            n.getUpdatedAt()
        );
    }

    public static ReminderResponse toReminderResponse(Reminder r) {
        return new ReminderResponse(
            r.getId(),
            r.getTask().getId(),
            r.getTask().getTitle(),
            r.getRemindAt(),
            r.getType(),
            r.isSent(),
            r.getSentAt(),
            r.isEmailSent(),
            r.getMessage(),
            r.getCreatedAt()
        );
    }

    public static NotificationResponse toNotificationResponse(Notification n) {
        return new NotificationResponse(
            n.getId(),
            n.getTaskId(),
            n.getTitle(),
            n.getMessage(),
            n.getType(),
            n.isRead(),
            n.getReadAt(),
            n.getCreatedAt()
        );
    }

    public static AttachmentResponse toAttachmentResponse(Attachment a) {
        return new AttachmentResponse(
            a.getId(),
            a.getTask().getId(),
            a.getOriginalFilename(),
            a.getContentType(),
            a.getFileSize(),
            a.getCreatedAt()
        );
    }

    public static DailyGoalResponse toDailyGoalResponse(DailyGoal g) {
        int target = Math.max(1, g.getTargetCount());
        int pct = Math.min(100, (int) Math.round((g.getCompletedCount() * 100.0) / target));
        String msg;
        if (g.isAchieved()) {
            msg = "Goal achieved! You completed " + g.getCompletedCount() + " of " + target + " tasks.";
        } else if (g.getCompletedCount() == 0) {
            msg = "Ready to start! Complete " + target + " tasks to reach today's goal.";
        } else {
            int remaining = target - g.getCompletedCount();
            msg = remaining + " more task" + (remaining == 1 ? "" : "s") + " to hit today's goal!";
        }
        return new DailyGoalResponse(
            g.getId(),
            g.getGoalDate(),
            target,
            g.getCompletedCount(),
            pct,
            g.isAchieved(),
            msg
        );
    }

    public static PomodoroSessionResponse toPomodoroResponse(PomodoroSession p) {
        return new PomodoroSessionResponse(
            p.getId(),
            p.getTask() != null ? p.getTask().getId() : null,
            p.getTask() != null ? p.getTask().getTitle() : null,
            p.getSessionType(),
            p.getDurationMinutes(),
            p.getElapsedSeconds(),
            p.isCompleted(),
            p.getStartedAt(),
            p.getEndedAt()
        );
    }

    public static ActivityLogResponse toActivityResponse(ActivityLog a) {
        return new ActivityLogResponse(
            a.getId(),
            a.getTaskId(),
            a.getAction(),
            a.getEntityType(),
            a.getDescription(),
            a.getCreatedAt()
        );
    }
}
