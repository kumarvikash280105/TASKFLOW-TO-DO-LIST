package com.taskflow.service.impl;

import com.taskflow.dto.recommendation.*;
import com.taskflow.entity.DailyGoal;
import com.taskflow.entity.Subtask;
import com.taskflow.entity.Task;
import com.taskflow.entity.UserPreference;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.repository.DailyGoalRepository;
import com.taskflow.repository.SubtaskRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserPreferenceRepository;
import com.taskflow.service.SmartRecommendationService;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SmartRecommendationServiceImpl implements SmartRecommendationService {

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("MMM d");

    private final TaskRepository taskRepository;
    private final SubtaskRepository subtaskRepository;
    private final DailyGoalRepository dailyGoalRepository;
    private final UserPreferenceRepository preferenceRepository;

    public SmartRecommendationServiceImpl(
        TaskRepository taskRepository,
        SubtaskRepository subtaskRepository,
        DailyGoalRepository dailyGoalRepository,
        UserPreferenceRepository preferenceRepository
    ) {
        this.taskRepository = taskRepository;
        this.subtaskRepository = subtaskRepository;
        this.dailyGoalRepository = dailyGoalRepository;
        this.preferenceRepository = preferenceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public SmartRecommendationResponse getRecommendations(Long userId) {
        LocalDate today = LocalDate.now();
        List<Task> allTasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        List<Task> activeTasks = allTasks.stream()
            .filter(t -> t.getStatus() != TaskStatus.COMPLETED && t.getStatus() != TaskStatus.CANCELLED)
            .toList();

        int dailyTarget = resolveDailyTarget(userId, today);

        List<RecommendedTaskItem> scored = activeTasks.stream()
            .map(task -> scoreTask(task, today))
            .sorted(Comparator.comparingInt(RecommendedTaskItem::score).reversed()
                .thenComparing(t -> t.dueDate() != null ? t.dueDate() : LocalDate.MAX))
            .toList();

        int pendingCount = (int) activeTasks.stream().filter(t -> t.getStatus() == TaskStatus.PENDING).count();
        int inProgressCount = (int) activeTasks.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        List<RecommendedTaskItem> overdueTasks = scored.stream().filter(RecommendedTaskItem::overdue).toList();
        List<RecommendedTaskItem> highPriorityTasks = scored.stream()
            .filter(t -> t.priority() == TaskPriority.HIGH)
            .toList();
        List<RecommendedTaskItem> approachingDeadlineTasks = scored.stream()
            .filter(t -> t.dueDate() != null && !t.dueDate().isBefore(today) && !t.dueDate().isAfter(today.plusDays(3)))
            .sorted(Comparator.comparing(RecommendedTaskItem::dueDate).thenComparing(Comparator.comparingInt(RecommendedTaskItem::score).reversed()))
            .toList();

        int dueTodayCount = (int) activeTasks.stream()
            .filter(t -> today.equals(t.getDueDate()))
            .count();
        int dueTomorrowCount = (int) activeTasks.stream()
            .filter(t -> today.plusDays(1).equals(t.getDueDate()))
            .count();

        List<OverloadedDayItem> overloadedDays = detectOverloadedDays(activeTasks, today, dailyTarget);
        RecommendedTaskItem top = scored.isEmpty() ? null : scored.get(0);

        String summaryMessage = buildSummaryMessage(
            activeTasks.size(),
            pendingCount,
            overdueTasks.size(),
            dueTodayCount,
            dueTomorrowCount,
            highPriorityTasks.size(),
            overloadedDays,
            top
        );

        List<RecommendationInsight> insights = buildInsights(
            activeTasks.size(),
            overdueTasks,
            highPriorityTasks,
            approachingDeadlineTasks,
            dueTodayCount,
            dueTomorrowCount,
            overloadedDays,
            top,
            dailyTarget
        );

        return new SmartRecommendationResponse(
            summaryMessage,
            activeTasks.size(),
            pendingCount,
            inProgressCount,
            overdueTasks.size(),
            highPriorityTasks.size(),
            dueTodayCount,
            dueTomorrowCount,
            top,
            scored.stream().limit(6).toList(),
            highPriorityTasks.stream().limit(6).toList(),
            approachingDeadlineTasks.stream().limit(6).toList(),
            overdueTasks.stream().limit(6).toList(),
            overloadedDays,
            insights
        );
    }

    private RecommendedTaskItem scoreTask(Task task, LocalDate today) {
        int score = 0;
        List<String> reasons = new ArrayList<>();
        boolean overdue = false;

        if (task.getDueDate() != null) {
            long daysDiff = ChronoUnit.DAYS.between(today, task.getDueDate());
            if (daysDiff < 0) {
                overdue = true;
                long daysLate = Math.abs(daysDiff);
                score += 100 + (int) Math.min(50, daysLate * 8);
                reasons.add(daysLate == 1 ? "Overdue by 1 day" : "Overdue by " + daysLate + " days");
            } else if (daysDiff == 0) {
                score += 75;
                reasons.add("Due today");
            } else if (daysDiff == 1) {
                score += 55;
                reasons.add("Due tomorrow");
            } else if (daysDiff <= 3) {
                score += 35;
                reasons.add("Due in " + daysDiff + " days");
            } else if (daysDiff <= 7) {
                score += 15;
                reasons.add("Due this week");
            }
        }

        if (task.getPriority() == TaskPriority.HIGH) {
            score += 40;
            reasons.add("High priority");
        } else if (task.getPriority() == TaskPriority.MEDIUM) {
            score += 20;
        } else {
            score += 5;
        }

        if (task.getStatus() == TaskStatus.IN_PROGRESS) {
            score += 15;
            reasons.add("Already in progress");
        }

        List<Subtask> subtasks = subtaskRepository.findByTaskIdOrderBySortOrderAscIdAsc(task.getId());
        if (!subtasks.isEmpty()) {
            long done = subtasks.stream().filter(Subtask::isCompleted).count();
            if (done * 2 >= subtasks.size()) {
                score += 10;
                reasons.add("Nearly finished (" + done + "/" + subtasks.size() + " subtasks)");
            }
        }

        if (reasons.isEmpty()) {
            reasons.add("Ready in backlog");
        }

        return new RecommendedTaskItem(
            task.getId(),
            task.getTitle(),
            task.getPriority(),
            task.getStatus(),
            task.getDueDate(),
            task.getCategory() != null ? task.getCategory().getName() : null,
            task.getCategory() != null ? task.getCategory().getColor() : null,
            score,
            String.join(" • ", reasons),
            overdue
        );
    }

    private List<OverloadedDayItem> detectOverloadedDays(List<Task> activeTasks, LocalDate today, int dailyTarget) {
        LocalDate horizon = today.plusDays(14);
        int overloadThreshold = Math.max(4, dailyTarget);

        Map<LocalDate, Long> countsByDate = activeTasks.stream()
            .filter(t -> t.getDueDate() != null && !t.getDueDate().isBefore(today) && !t.getDueDate().isAfter(horizon))
            .collect(Collectors.groupingBy(Task::getDueDate, TreeMap::new, Collectors.counting()));

        List<OverloadedDayItem> overloaded = new ArrayList<>();
        for (Map.Entry<LocalDate, Long> entry : countsByDate.entrySet()) {
            int count = entry.getValue().intValue();
            if (count > overloadThreshold || count >= 6) {
                LocalDate date = entry.getKey();
                String dateLabel = date.equals(today) ? "Today"
                    : date.equals(today.plusDays(1)) ? "Tomorrow"
                    : date.format(SHORT_DATE);
                overloaded.add(new OverloadedDayItem(
                    date,
                    count,
                    dailyTarget,
                    dateLabel + " has " + count + " tasks scheduled (above your daily goal of " + dailyTarget + "). Consider spreading lower-priority items."
                ));
            }
        }
        return overloaded;
    }

    private String buildSummaryMessage(
        int totalActive,
        int pendingCount,
        int overdueCount,
        int dueTodayCount,
        int dueTomorrowCount,
        int highPriorityCount,
        List<OverloadedDayItem> overloadedDays,
        RecommendedTaskItem top
    ) {
        if (totalActive == 0) {
            return "You're all caught up! You have 0 active tasks remaining—great time to set tomorrow's goal or recharge.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("You have ").append(pendingCount).append(pendingCount == 1 ? " pending task" : " pending tasks");
        if (totalActive > pendingCount) {
            sb.append(" (").append(totalActive).append(" active total)");
        }
        sb.append(". ");

        if (overdueCount > 0) {
            sb.append(overdueCount).append(overdueCount == 1 ? " task is overdue. " : " tasks are overdue. ");
        } else if (dueTodayCount > 0) {
            sb.append(dueTodayCount).append(dueTodayCount == 1 ? " task is due today. " : " tasks are due today. ");
        }

        if (dueTomorrowCount > 0) {
            sb.append(dueTomorrowCount).append(dueTomorrowCount == 1 ? " task has a deadline tomorrow. " : " tasks have deadlines tomorrow. ");
        }

        if (highPriorityCount > 0 && overdueCount == 0 && dueTodayCount == 0 && dueTomorrowCount == 0) {
            sb.append(highPriorityCount).append(highPriorityCount == 1 ? " high-priority task needs focus. " : " high-priority tasks need focus. ");
        }

        if (!overloadedDays.isEmpty()) {
            sb.append("Heavy workload detected on ").append(overloadedDays.get(0).date().format(SHORT_DATE)).append(". ");
        }

        if (top != null) {
            sb.append("Consider completing \"").append(top.title()).append("\" first.");
        }

        return sb.toString().trim();
    }

    private List<RecommendationInsight> buildInsights(
        int totalActive,
        List<RecommendedTaskItem> overdueTasks,
        List<RecommendedTaskItem> highPriorityTasks,
        List<RecommendedTaskItem> approaching,
        int dueTodayCount,
        int dueTomorrowCount,
        List<OverloadedDayItem> overloadedDays,
        RecommendedTaskItem top,
        int dailyTarget
    ) {
        List<RecommendationInsight> list = new ArrayList<>();

        if (totalActive == 0) {
            list.add(new RecommendationInsight(
                "GOAL",
                "success",
                "Clear Backlog",
                "All tasks are completed! Create a new task or adjust your daily goal to keep momentum going."
            ));
            return list;
        }

        if (!overdueTasks.isEmpty()) {
            list.add(new RecommendationInsight(
                "OVERDUE",
                "danger",
                overdueTasks.size() + " Overdue Task" + (overdueTasks.size() == 1 ? "" : "s"),
                "Clear \"" + overdueTasks.get(0).title() + "\" first or reschedule overdue items to keep your plan realistic."
            ));
        }

        if (dueTodayCount > 0 || dueTomorrowCount > 0) {
            list.add(new RecommendationInsight(
                "DEADLINE",
                "warning",
                "Approaching Deadlines",
                dueTodayCount + " due today and " + dueTomorrowCount + " due tomorrow (" + approaching.size() + " within 3 days)."
            ));
        }

        if (!highPriorityTasks.isEmpty()) {
            list.add(new RecommendationInsight(
                "HIGH_PRIORITY",
                "primary",
                highPriorityTasks.size() + " High-Priority Task" + (highPriorityTasks.size() == 1 ? "" : "s"),
                "Tackle high-impact item \"" + highPriorityTasks.get(0).title() + "\" during peak focus hours."
            ));
        }

        if (!overloadedDays.isEmpty()) {
            list.add(new RecommendationInsight(
                "WORKLOAD",
                "warning",
                "Busy Day Alert",
                overloadedDays.get(0).message()
            ));
        } else if (top != null) {
            list.add(new RecommendationInsight(
                "GOAL",
                "success",
                "Balanced Schedule",
                "Upcoming days stay within your " + dailyTarget + "-task daily capacity. Recommended start: \"" + top.title() + "\"."
            ));
        }

        return list;
    }

    private int resolveDailyTarget(Long userId, LocalDate today) {
        return dailyGoalRepository.findByUserIdAndGoalDate(userId, today)
            .map(DailyGoal::getTargetCount)
            .orElseGet(() -> preferenceRepository.findByUserId(userId)
                .map(UserPreference::getDefaultDailyGoal)
                .orElse(5));
    }
}
