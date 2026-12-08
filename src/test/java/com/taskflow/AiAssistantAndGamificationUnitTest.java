package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.taskflow.config.AppProperties;
import com.taskflow.dto.ai.StudyPlanRequest;
import com.taskflow.dto.ai.StudyPlanResponse;
import com.taskflow.dto.gamification.AchievementResponse;
import com.taskflow.dto.gamification.GamificationOverviewResponse;
import com.taskflow.entity.StudyPlan;
import com.taskflow.entity.User;
import com.taskflow.entity.UserAchievement;
import com.taskflow.entity.UserGamification;
import com.taskflow.entity.enums.PomodoroSessionType;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.notification.EmailNotificationService;
import com.taskflow.repository.*;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.DailyGoalService;
import com.taskflow.service.TaskService;
import com.taskflow.service.impl.AiAssistantServiceImpl;
import com.taskflow.service.impl.GamificationServiceImpl;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class AiAssistantAndGamificationUnitTest {

    @Mock private StudyPlanRepository planRepository;
    @Mock private StudyPlanItemRepository itemRepository;
    @Mock private UserRepository userRepository;
    @Mock private TaskService taskService;
    @Mock private ActivityLogService activityLogService;

    @Mock private UserGamificationRepository gamificationRepository;
    @Mock private UserAchievementRepository achievementRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private DailyGoalRepository dailyGoalRepository;
    @Mock private HabitLogRepository habitLogRepository;
    @Mock private PomodoroSessionRepository pomodoroRepository;
    @Mock private DailyGoalService dailyGoalService;

    @Test
    void aiAssistantGenerates15DayJavaInterviewPlanFromPrompt() {
        AiAssistantServiceImpl aiService = new AiAssistantServiceImpl(
            planRepository, itemRepository, userRepository, taskService, activityLogService
        );
        User u = new User();
        u.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(planRepository.save(any(StudyPlan.class))).thenAnswer(inv -> {
            StudyPlan p = inv.getArgument(0);
            p.setId(100L);
            return p;
        });

        StudyPlanResponse plan = aiService.generatePlan(
            1L,
            new StudyPlanRequest("I want to prepare for my Java interview in 15 days.", null, 2)
        );

        assertThat(plan.id()).isEqualTo(100L);
        assertThat(plan.topic()).isEqualTo("Java & Spring Interview");
        assertThat(plan.durationDays()).isEqualTo(15);
        assertThat(plan.items()).hasSize(15);
        assertThat(plan.items().get(0).dayNumber()).isEqualTo(1);
    }

    @Test
    void gamificationUnlocksTasksStreakAndFocusMasterBadges() {
        GamificationServiceImpl service = new GamificationServiceImpl(
            gamificationRepository, achievementRepository, userRepository,
            taskRepository, dailyGoalRepository, habitLogRepository, pomodoroRepository, dailyGoalService
        );
        User u = new User();
        u.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(taskRepository.countByUserIdAndStatus(1L, TaskStatus.COMPLETED)).thenReturn(5L);
        when(dailyGoalRepository.findByUserIdOrderByGoalDateDesc(1L)).thenReturn(List.of());
        when(habitLogRepository.countByUserIdAndCompletedTrue(1L)).thenReturn(0L);
        when(dailyGoalService.calculateStreakDays(1L)).thenReturn(7);
        when(pomodoroRepository.sumFocusMinutesSince(eq(1L), eq(PomodoroSessionType.WORK), any())).thenReturn(600L);
        when(pomodoroRepository.sumElapsedSecondsSince(eq(1L), eq(PomodoroSessionType.STOPWATCH), any())).thenReturn(0L);
        when(taskRepository.countCompletedSince(eq(1L), eq(TaskStatus.COMPLETED), any())).thenReturn(5L);
        when(habitLogRepository.findByUserIdAndLogDateBetweenAndCompletedTrue(eq(1L), any(), any())).thenReturn(List.of());
        when(achievementRepository.existsByUserIdAndBadgeCode(anyLong(), anyString())).thenReturn(false);
        when(achievementRepository.findByUserIdOrderByUnlockedAtDesc(1L)).thenReturn(List.of());
        when(gamificationRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(gamificationRepository.save(any(UserGamification.class))).thenAnswer(inv -> inv.getArgument(0));

        GamificationOverviewResponse res = service.getOverview(1L);

        verify(achievementRepository, atLeast(4)).save(any(UserAchievement.class));
        assertThat(res.tasksCompletedCount()).isEqualTo(5);
        assertThat(res.focusMinutesTotal()).isEqualTo(600L);
        assertThat(res.achievements()).extracting(AchievementResponse::badgeCode)
            .contains("COMPLETE_5_TASKS", "STREAK_7_DAYS", "FOCUS_10_HOURS");
    }

    @Test
    void emailServiceUsesJavaMailSenderOnlyWhenEnabled() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        @SuppressWarnings("unchecked")
        org.springframework.beans.factory.ObjectProvider<JavaMailSender> provider = mock(org.springframework.beans.factory.ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        AppProperties props = new AppProperties();
        props.getMail().setFrom("noreply@taskflow.app");
        props.getMail().setEnabled(false);

        EmailNotificationService emailService = new EmailNotificationService(provider, props);
        assertThat(emailService.sendEmail("dev@example.com", "Test", "Body")).isFalse();
        verifyNoInteractions(mailSender);

        props.getMail().setEnabled(true);
        assertThat(emailService.sendEmail("dev@example.com", "Test", "Body")).isTrue();
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
    }
}
