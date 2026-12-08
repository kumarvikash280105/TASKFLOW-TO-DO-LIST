package com.taskflow.service.impl;

import com.taskflow.config.CacheConfig;
import com.taskflow.dto.analytics.*;
import com.taskflow.entity.Category;
import com.taskflow.entity.Task;
import com.taskflow.entity.enums.PomodoroSessionType;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.repository.CategoryRepository;
import com.taskflow.repository.PomodoroSessionRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.service.AnalyticsService;
import com.taskflow.service.DailyGoalService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("MMM d");
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMM yyyy");

    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final PomodoroSessionRepository pomodoroRepository;
    private final DailyGoalService dailyGoalService;

    public AnalyticsServiceImpl(
        TaskRepository taskRepository,
        CategoryRepository categoryRepository,
        PomodoroSessionRepository pomodoroRepository,
        DailyGoalService dailyGoalService
    ) {
        this.taskRepository = taskRepository;
        this.categoryRepository = categoryRepository;
        this.pomodoroRepository = pomodoroRepository;
        this.dailyGoalService = dailyGoalService;
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId")
    public AnalyticsOverviewResponse getOverview(Long userId) {
        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        List<Category> categories = categoryRepository.findByUserIdOrderByNameAsc(userId);

        long total = tasks.size();
        long completed = tasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long pending = tasks.stream().filter(t -> t.getStatus() == TaskStatus.PENDING).count();
        long inProgress = tasks.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        LocalDate today = LocalDate.now();
        long overdue = tasks.stream()
            .filter(t -> t.getDueDate() != null
                && t.getDueDate().isBefore(today)
                && t.getStatus() != TaskStatus.COMPLETED
                && t.getStatus() != TaskStatus.CANCELLED)
            .count();

        double productivityPct = total == 0 ? 0.0 : Math.round((completed * 1000.0) / total) / 10.0;

        List<AnalyticsSeriesPoint> daily = buildDailySeries(tasks, today, 7);
        List<AnalyticsSeriesPoint> weekly = buildWeeklySeries(tasks, today, 6);
        List<AnalyticsSeriesPoint> monthly = buildMonthlySeries(tasks, today, 6);

        String mostProductiveDay = findMostProductiveDay(tasks);
        List<CategoryBreakdownItem> categoryDist = buildCategoryBreakdown(tasks, categories);
        List<PriorityBreakdownItem> priorityDist = buildPriorityBreakdown(tasks);
        int streak = dailyGoalService.calculateStreakDays(userId);
        long focusMinutes = pomodoroRepository.sumFocusMinutesSince(
            userId, PomodoroSessionType.WORK, today.minusDays(6).atStartOfDay()
        );

        return new AnalyticsOverviewResponse(
            daily,
            weekly,
            monthly,
            total,
            completed,
            pending,
            inProgress,
            overdue,
            productivityPct,
            mostProductiveDay,
            categoryDist,
            priorityDist,
            streak,
            focusMinutes
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalyticsSeriesPoint> getWeeklySeries(Long userId) {
        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        return buildWeeklySeries(tasks, LocalDate.now(), 6);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalyticsSeriesPoint> getMonthlySeries(Long userId) {
        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        return buildMonthlySeries(tasks, LocalDate.now(), 6);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryBreakdownItem> getCategoryDistribution(Long userId) {
        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        List<Category> categories = categoryRepository.findByUserIdOrderByNameAsc(userId);
        return buildCategoryBreakdown(tasks, categories);
    }

    private List<AnalyticsSeriesPoint> buildDailySeries(List<Task> tasks, LocalDate today, int days) {
        List<AnalyticsSeriesPoint> points = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long completed = tasks.stream()
                .filter(t -> t.getCompletedAt() != null && t.getCompletedAt().toLocalDate().equals(day))
                .count();
            long created = tasks.stream()
                .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().toLocalDate().equals(day))
                .count();
            points.add(new AnalyticsSeriesPoint(day.format(DAY_FMT), completed, created));
        }
        return points;
    }

    private List<AnalyticsSeriesPoint> buildWeeklySeries(List<Task> tasks, LocalDate today, int weeks) {
        List<AnalyticsSeriesPoint> points = new ArrayList<>();
        LocalDate currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate start = currentWeekStart.minusWeeks(i);
            LocalDate end = start.plusDays(6);
            long completed = tasks.stream()
                .filter(t -> t.getCompletedAt() != null)
                .filter(t -> {
                    LocalDate d = t.getCompletedAt().toLocalDate();
                    return !d.isBefore(start) && !d.isAfter(end);
                })
                .count();
            long created = tasks.stream()
                .filter(t -> t.getCreatedAt() != null)
                .filter(t -> {
                    LocalDate d = t.getCreatedAt().toLocalDate();
                    return !d.isBefore(start) && !d.isAfter(end);
                })
                .count();
            points.add(new AnalyticsSeriesPoint("Wk " + start.format(DAY_FMT), completed, created));
        }
        return points;
    }

    private List<AnalyticsSeriesPoint> buildMonthlySeries(List<Task> tasks, LocalDate today, int months) {
        List<AnalyticsSeriesPoint> points = new ArrayList<>();
        YearMonth currentMonth = YearMonth.from(today);
        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = currentMonth.minusMonths(i);
            long completed = tasks.stream()
                .filter(t -> t.getCompletedAt() != null && YearMonth.from(t.getCompletedAt().toLocalDate()).equals(ym))
                .count();
            long created = tasks.stream()
                .filter(t -> t.getCreatedAt() != null && YearMonth.from(t.getCreatedAt().toLocalDate()).equals(ym))
                .count();
            points.add(new AnalyticsSeriesPoint(ym.format(MONTH_FMT), completed, created));
        }
        return points;
    }

    private String findMostProductiveDay(List<Task> tasks) {
        Map<DayOfWeek, Long> byDay = tasks.stream()
            .filter(t -> t.getStatus() == TaskStatus.COMPLETED && t.getCompletedAt() != null)
            .collect(Collectors.groupingBy(t -> t.getCompletedAt().getDayOfWeek(), Collectors.counting()));
        if (byDay.isEmpty()) {
            return "No completions yet";
        }
        DayOfWeek best = Collections.max(byDay.entrySet(), Map.Entry.comparingByValue()).getKey();
        return best.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    private List<CategoryBreakdownItem> buildCategoryBreakdown(List<Task> tasks, List<Category> categories) {
        List<CategoryBreakdownItem> items = new ArrayList<>();
        for (Category c : categories) {
            List<Task> catTasks = tasks.stream()
                .filter(t -> t.getCategory() != null && t.getCategory().getId().equals(c.getId()))
                .toList();
            long done = catTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
            items.add(new CategoryBreakdownItem(c.getId(), c.getName(), c.getColor(), catTasks.size(), done));
        }
        List<Task> uncategorized = tasks.stream().filter(t -> t.getCategory() == null).toList();
        if (!uncategorized.isEmpty()) {
            long done = uncategorized.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
            items.add(new CategoryBreakdownItem(null, "Uncategorized", "#94a3b8", uncategorized.size(), done));
        }
        return items;
    }

    private List<PriorityBreakdownItem> buildPriorityBreakdown(List<Task> tasks) {
        List<PriorityBreakdownItem> items = new ArrayList<>();
        for (TaskPriority p : TaskPriority.values()) {
            List<Task> pTasks = tasks.stream().filter(t -> t.getPriority() == p).toList();
            long done = pTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
            items.add(new PriorityBreakdownItem(p, pTasks.size(), done));
        }
        return items;
    }
}
