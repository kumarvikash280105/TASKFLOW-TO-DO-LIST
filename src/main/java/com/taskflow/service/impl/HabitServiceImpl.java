package com.taskflow.service.impl;

import com.taskflow.config.CacheConfig;
import com.taskflow.dto.habit.HabitDashboardResponse;
import com.taskflow.dto.habit.HabitRequest;
import com.taskflow.dto.habit.HabitResponse;
import com.taskflow.dto.habit.HeatmapDayDto;
import com.taskflow.entity.Habit;
import com.taskflow.entity.HabitLog;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.ActivityAction;
import com.taskflow.entity.enums.HabitFrequency;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.HabitLogRepository;
import com.taskflow.repository.HabitRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.HabitService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HabitServiceImpl implements HabitService {

    private record StarterHabit(String name, String desc, String color, String icon) {}

    private static final List<StarterHabit> STARTER_HABITS = List.of(
        new StarterHabit("Study DSA – Daily", "Solve 2 data structures & algorithms problems", "#4f46e5", "bi-diagram-3"),
        new StarterHabit("Read Books – Daily", "Read 20 pages of technical or personal growth books", "#0ea5e9", "bi-book"),
        new StarterHabit("Exercise – Daily", "30 minutes workout, running, or mobility", "#10b981", "bi-heart-pulse"),
        new StarterHabit("Practice Java – Daily", "Build features or practice core Java & Spring", "#f59e0b", "bi-code-slash")
    );

    private final HabitRepository habitRepository;
    private final HabitLogRepository habitLogRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    public HabitServiceImpl(
        HabitRepository habitRepository,
        HabitLogRepository habitLogRepository,
        TaskRepository taskRepository,
        UserRepository userRepository,
        ActivityLogService activityLogService
    ) {
        this.habitRepository = habitRepository;
        this.habitLogRepository = habitLogRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.activityLogService = activityLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public HabitDashboardResponse getDashboard(Long userId) {
        LocalDate today = LocalDate.now();
        List<Habit> habits = habitRepository.findByUserIdOrderByCreatedAtAsc(userId);
        List<HabitResponse> habitDtos = habits.stream()
            .map(h -> buildHabitResponse(h, today))
            .toList();

        int completedTodayCount = (int) habitDtos.stream().filter(HabitResponse::completedToday).count();
        int bestCurrent = habitDtos.stream().mapToInt(HabitResponse::currentStreak).max().orElse(0);
        int bestLongest = habitDtos.stream().mapToInt(HabitResponse::longestStreak).max().orElse(0);
        List<HeatmapDayDto> heatmap = buildHeatmap(userId, today);

        return new HabitDashboardResponse(
            habitDtos,
            habitDtos.size(),
            completedTodayCount,
            bestCurrent,
            bestLongest,
            heatmap
        );
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId")
    })
    public HabitResponse create(Long userId, HabitRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Habit habit = new Habit();
        habit.setUser(user);
        applyFields(habit, request);
        Habit saved = habitRepository.save(habit);
        activityLogService.log(user, null, ActivityAction.CREATED, "HABIT", "Created habit '" + saved.getName() + "'");
        return buildHabitResponse(saved, LocalDate.now());
    }

    @Override
    @Transactional
    public HabitResponse update(Long userId, Long habitId, HabitRequest request) {
        Habit habit = habitRepository.findByIdAndUserId(habitId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Habit not found."));
        applyFields(habit, request);
        return buildHabitResponse(habitRepository.save(habit), LocalDate.now());
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId")
    })
    public HabitResponse toggle(Long userId, Long habitId, LocalDate date) {
        Habit habit = habitRepository.findByIdAndUserId(habitId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Habit not found."));
        LocalDate targetDate = date != null ? date : LocalDate.now();

        Optional<HabitLog> existing = habitLogRepository.findByHabitIdAndLogDate(habitId, targetDate);
        if (existing.isPresent()) {
            HabitLog log = existing.get();
            log.setCompleted(!log.isCompleted());
            habitLogRepository.save(log);
        } else {
            HabitLog log = new HabitLog();
            log.setHabit(habit);
            log.setUser(habit.getUser());
            log.setLogDate(targetDate);
            log.setCompleted(true);
            habitLogRepository.save(log);
        }

        return buildHabitResponse(habit, LocalDate.now());
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId")
    })
    public List<HabitResponse> seedStarterHabits(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        Set<String> existingNames = habitRepository.findByUserIdOrderByCreatedAtAsc(userId).stream()
            .map(h -> h.getName().toLowerCase(Locale.ROOT))
            .collect(Collectors.toSet());

        List<Habit> created = new ArrayList<>();
        for (StarterHabit seed : STARTER_HABITS) {
            if (!existingNames.contains(seed.name().toLowerCase(Locale.ROOT))) {
                Habit h = new Habit();
                h.setUser(user);
                h.setName(seed.name());
                h.setDescription(seed.desc());
                h.setFrequency(HabitFrequency.DAILY);
                h.setTargetPerWeek(7);
                h.setColor(seed.color());
                h.setIcon(seed.icon());
                created.add(habitRepository.save(h));
            }
        }
        LocalDate today = LocalDate.now();
        return created.stream().map(h -> buildHabitResponse(h, today)).toList();
    }

    @Override
    @Transactional
    public void delete(Long userId, Long habitId) {
        Habit habit = habitRepository.findByIdAndUserId(habitId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Habit not found."));
        habitRepository.delete(habit);
    }

    private void applyFields(Habit habit, HabitRequest request) {
        habit.setName(request.name().trim());
        habit.setDescription(request.description() != null ? request.description().trim() : null);
        HabitFrequency freq = request.frequency() != null ? request.frequency() : HabitFrequency.DAILY;
        habit.setFrequency(freq);
        int defaultTarget = freq == HabitFrequency.DAILY ? 7 : 3;
        habit.setTargetPerWeek(request.targetPerWeek() != null ? request.targetPerWeek() : defaultTarget);
        habit.setColor(request.color() != null && !request.color().isBlank() ? request.color().trim() : "#10b981");
        habit.setIcon(request.icon() != null && !request.icon().isBlank() ? request.icon().trim() : "bi-check2-circle");
    }

    private HabitResponse buildHabitResponse(Habit habit, LocalDate today) {
        List<HabitLog> logs = habitLogRepository.findByHabitIdAndCompletedTrueOrderByLogDateAsc(habit.getId());
        Set<LocalDate> dates = logs.stream().map(HabitLog::getLogDate).collect(Collectors.toCollection(TreeSet::new));

        boolean completedToday = dates.contains(today);

        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int weeklyDone = (int) dates.stream()
            .filter(d -> !d.isBefore(weekStart) && !d.isAfter(today))
            .count();
        int weeklyPct = Math.min(100, (int) Math.round((weeklyDone * 100.0) / Math.max(1, habit.getTargetPerWeek())));

        LocalDate monthStart = today.withDayOfMonth(1);
        int monthlyDone = (int) dates.stream()
            .filter(d -> !d.isBefore(monthStart) && !d.isAfter(today))
            .count();
        int expectedMonthDays = Math.max(1, (int) Math.ceil(today.getDayOfMonth() * (habit.getTargetPerWeek() / 7.0)));
        int monthlyPct = Math.min(100, (int) Math.round((monthlyDone * 100.0) / expectedMonthDays));

        int currentStreak = calculateCurrentStreak(dates, today);
        int longestStreak = calculateLongestStreak(dates);

        LocalDate sevenAgo = today.minusDays(6);
        List<LocalDate> recent = dates.stream()
            .filter(d -> !d.isBefore(sevenAgo) && !d.isAfter(today))
            .toList();

        return new HabitResponse(
            habit.getId(),
            habit.getName(),
            habit.getDescription(),
            habit.getFrequency(),
            habit.getTargetPerWeek(),
            habit.getColor(),
            habit.getIcon(),
            completedToday,
            weeklyDone,
            weeklyPct,
            monthlyDone,
            monthlyPct,
            currentStreak,
            longestStreak,
            recent
        );
    }

    private static int calculateCurrentStreak(Set<LocalDate> dates, LocalDate today) {
        int streak = 0;
        LocalDate cursor = dates.contains(today) ? today : today.minusDays(1);
        while (dates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private static int calculateLongestStreak(Set<LocalDate> dates) {
        int best = 0;
        int current = 0;
        LocalDate prev = null;
        for (LocalDate d : dates) {
            if (prev != null && prev.plusDays(1).equals(d)) {
                current++;
            } else {
                current = 1;
            }
            if (current > best) best = current;
            prev = d;
        }
        return best;
    }

    private List<HeatmapDayDto> buildHeatmap(Long userId, LocalDate today) {
        int totalDays = 140; // 20 weeks
        LocalDate start = today.minusDays(totalDays - 1L);

        Map<LocalDate, Long> habitCounts = habitLogRepository
            .findByUserIdAndLogDateBetweenAndCompletedTrue(userId, start, today)
            .stream()
            .collect(Collectors.groupingBy(HabitLog::getLogDate, Collectors.counting()));

        Map<LocalDate, Long> taskCounts = taskRepository
            .findCompletedBetween(userId, TaskStatus.COMPLETED, start.atStartOfDay(), today.atTime(LocalTime.MAX))
            .stream()
            .filter(t -> t.getCompletedAt() != null)
            .collect(Collectors.groupingBy(t -> t.getCompletedAt().toLocalDate(), Collectors.counting()));

        List<HeatmapDayDto> days = new ArrayList<>(totalDays);
        for (int i = 0; i < totalDays; i++) {
            LocalDate d = start.plusDays(i);
            int h = habitCounts.getOrDefault(d, 0L).intValue();
            int t = taskCounts.getOrDefault(d, 0L).intValue();
            int total = h + t;
            int level = total == 0 ? 0 : (total == 1 ? 1 : (total <= 3 ? 2 : (total <= 5 ? 3 : 4)));
            days.add(new HeatmapDayDto(d, h, t, total, level));
        }
        return days;
    }
}
