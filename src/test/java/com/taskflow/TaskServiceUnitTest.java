package com.taskflow;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.taskflow.dto.task.TaskRequest;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.*;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.*;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.DailyGoalService;
import com.taskflow.service.impl.TaskServiceImpl;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TaskServiceUnitTest {

    @Mock private TaskRepository taskRepository;
    @Mock private UserRepository userRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private SubtaskRepository subtaskRepository;
    @Mock private ReminderRepository reminderRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private NoteRepository noteRepository;
    @Mock private PomodoroSessionRepository pomodoroRepository;
    @Mock private ActivityLogService activityLogService;
    @Mock private DailyGoalService dailyGoalService;

    @InjectMocks
    private TaskServiceImpl taskService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setUsername("vikash");
        user.setFullName("Vikash Kumar");
    }

    @Test
    void createTaskPersistsAndLogsActivity() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(42L);
            return t;
        });

        TaskRequest req = new TaskRequest(
            "Prepare Flyway Migration", "Add V1-V3 scripts", null, TaskPriority.HIGH,
            TaskStatus.PENDING, LocalDate.now(), LocalDate.now().plusDays(1),
            null, null, null, RecurrenceType.NONE, 1, null, null
        );
        TaskResponse res = taskService.create(1L, req);

        assertThat(res.id()).isEqualTo(42L);
        assertThat(res.title()).isEqualTo("Prepare Flyway Migration");
        assertThat(res.priority()).isEqualTo(TaskPriority.HIGH);
        verify(activityLogService).log(eq(user), eq(42L), eq(ActivityAction.CREATED), eq("TASK"), anyString());
    }

    @Test
    void completeRecurringTaskSpawnsNextOccurrenceAndSyncsDailyGoal() {
        Task task = new Task();
        task.setId(10L);
        task.setUser(user);
        task.setTitle("Daily DSA");
        task.setPriority(TaskPriority.HIGH);
        task.setStatus(TaskStatus.PENDING);
        task.setDueDate(LocalDate.of(2026, 12, 8));
        task.setRecurrenceType(RecurrenceType.DAILY);
        task.setRecurrenceInterval(1);

        when(taskRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(subtaskRepository.findByTaskIdOrderBySortOrderAscIdAsc(any())).thenReturn(Collections.emptyList());

        TaskResponse updated = taskService.updateStatus(1L, 10L, TaskStatus.COMPLETED);

        assertThat(updated.status()).isEqualTo(TaskStatus.COMPLETED);
        verify(dailyGoalService).syncTodayGoalProgress(1L);
        verify(taskRepository, times(2)).save(any(Task.class));
    }

    @Test
    void skipOccurrenceThrowsForNonRecurringAndAdvancesForWeekly() {
        Task oneTime = new Task();
        oneTime.setId(5L);
        oneTime.setUser(user);
        oneTime.setRecurrenceType(RecurrenceType.NONE);
        when(taskRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(oneTime));

        assertThatThrownBy(() -> taskService.skipOccurrence(1L, 5L))
            .isInstanceOf(BadRequestException.class);

        Task weekly = new Task();
        weekly.setId(6L);
        weekly.setUser(user);
        weekly.setTitle("Weekly Sync");
        weekly.setDueDate(LocalDate.of(2026, 12, 8));
        weekly.setRecurrenceType(RecurrenceType.WEEKLY);
        weekly.setRecurrenceInterval(1);
        when(taskRepository.findByIdAndUserId(6L, 1L)).thenReturn(Optional.of(weekly));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(subtaskRepository.findByTaskIdOrderBySortOrderAscIdAsc(6L)).thenReturn(Collections.emptyList());

        TaskResponse skipped = taskService.skipOccurrence(1L, 6L);
        assertThat(skipped.dueDate()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    void nonOwnerAccessThrowsResourceNotFound() {
        when(taskRepository.findByIdAndUserId(99L, 2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> taskService.getById(2L, 99L))
            .isInstanceOf(ResourceNotFoundException.class);
    }
}
