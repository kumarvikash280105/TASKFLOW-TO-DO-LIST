package com.taskflow.service.impl;

import com.taskflow.config.CacheConfig;
import com.taskflow.dto.pomodoro.PomodoroSessionRequest;
import com.taskflow.dto.pomodoro.PomodoroSessionResponse;
import com.taskflow.dto.pomodoro.PomodoroSummaryResponse;
import com.taskflow.dto.pomodoro.StopwatchSummaryResponse;
import com.taskflow.entity.PomodoroSession;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.PomodoroSessionType;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.PomodoroSessionRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.PomodoroService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PomodoroServiceImpl implements PomodoroService {

    private final PomodoroSessionRepository pomodoroRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;

    public PomodoroServiceImpl(
        PomodoroSessionRepository pomodoroRepository,
        UserRepository userRepository,
        TaskRepository taskRepository
    ) {
        this.pomodoroRepository = pomodoroRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PomodoroSummaryResponse getSummary(Long userId) {
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        List<PomodoroSession> recent = pomodoroRepository.findTop20ByUserIdAndSessionTypeNotOrderByStartedAtDesc(
            userId, PomodoroSessionType.STOPWATCH
        );
        long totalWorkSessions = pomodoroRepository.countByUserIdAndSessionTypeAndCompletedTrue(userId, PomodoroSessionType.WORK);
        long todayWorkSessions = recent.stream()
            .filter(s -> s.getSessionType() == PomodoroSessionType.WORK
                && s.isCompleted()
                && !s.getStartedAt().isBefore(startOfToday))
            .count();
        long totalFocusMinutes = pomodoroRepository.sumFocusMinutesSince(
            userId, PomodoroSessionType.WORK, LocalDateTime.of(2000, 1, 1, 0, 0)
        );
        long todayFocusMinutes = pomodoroRepository.sumFocusMinutesSince(
            userId, PomodoroSessionType.WORK, startOfToday
        );

        return new PomodoroSummaryResponse(
            totalWorkSessions,
            todayWorkSessions,
            totalFocusMinutes,
            todayFocusMinutes,
            recent.stream().map(TaskFlowMapper::toPomodoroResponse).toList()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public StopwatchSummaryResponse getStopwatchSummary(Long userId) {
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        List<PomodoroSession> recent = pomodoroRepository.findTop20ByUserIdAndSessionTypeOrderByStartedAtDesc(
            userId, PomodoroSessionType.STOPWATCH
        );
        long totalSessions = pomodoroRepository.countByUserIdAndSessionTypeAndCompletedTrue(userId, PomodoroSessionType.STOPWATCH);
        long todaySessions = recent.stream()
            .filter(s -> s.isCompleted() && !s.getStartedAt().isBefore(startOfToday))
            .count();
        long totalSeconds = pomodoroRepository.sumElapsedSecondsSince(
            userId, PomodoroSessionType.STOPWATCH, LocalDateTime.of(2000, 1, 1, 0, 0)
        );
        long todaySeconds = pomodoroRepository.sumElapsedSecondsSince(
            userId, PomodoroSessionType.STOPWATCH, startOfToday
        );

        return new StopwatchSummaryResponse(
            totalSessions,
            todaySessions,
            totalSeconds,
            todaySeconds,
            recent.stream().map(TaskFlowMapper::toPomodoroResponse).toList()
        );
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_SCORE, key = "#userId")
    })
    public PomodoroSessionResponse recordSession(Long userId, PomodoroSessionRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        PomodoroSession session = new PomodoroSession();
        session.setUser(user);
        if (request.taskId() != null) {
            Task task = taskRepository.findByIdAndUserId(request.taskId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Linked task not found."));
            session.setTask(task);
        }
        session.setSessionType(request.sessionType());
        int elapsedSec = request.elapsedSeconds() != null
            ? request.elapsedSeconds()
            : request.durationMinutes() * 60;
        int durationMins = request.durationMinutes() > 0
            ? request.durationMinutes()
            : Math.max(1, (int) Math.round(elapsedSec / 60.0));
        session.setDurationMinutes(durationMins);
        session.setElapsedSeconds(elapsedSec);
        session.setCompleted(request.completed());
        LocalDateTime ended = LocalDateTime.now();
        session.setEndedAt(ended);
        session.setStartedAt(ended.minusSeconds(elapsedSec));

        return TaskFlowMapper.toPomodoroResponse(pomodoroRepository.save(session));
    }

    @Override
    @Transactional
    public void deleteSession(Long userId, Long sessionId) {
        PomodoroSession session = pomodoroRepository.findByIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Focus session not found."));
        pomodoroRepository.delete(session);
    }

    @Override
    @Transactional
    public void clearSessions(Long userId) {
        pomodoroRepository.deleteByUserIdAndSessionTypeNot(userId, PomodoroSessionType.STOPWATCH);
    }

    @Override
    @Transactional
    public void clearStopwatchSessions(Long userId) {
        pomodoroRepository.deleteByUserIdAndSessionType(userId, PomodoroSessionType.STOPWATCH);
    }
}
