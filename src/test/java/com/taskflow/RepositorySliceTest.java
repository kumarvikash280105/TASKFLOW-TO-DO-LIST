package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.taskflow.entity.Habit;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.HabitFrequency;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.repository.HabitRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:taskflow_slice;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
class RepositorySliceTest {

    @Autowired private UserRepository userRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private HabitRepository habitRepository;

    @Test
    void flywayValidatedJpaQueriesWorkForTasksAndHabits() {
        User u = new User();
        u.setFullName("Repo Tester");
        u.setUsername("repo_tester");
        u.setEmail("repo@example.com");
        u.setPasswordHash("hashed");
        u = userRepository.save(u);

        Task t = new Task();
        t.setUser(u);
        t.setTitle("Study Spring JPA");
        t.setPriority(TaskPriority.HIGH);
        t.setStatus(TaskStatus.PENDING);
        t.setDueDate(LocalDate.now());
        taskRepository.save(t);

        Habit h = new Habit();
        h.setUser(u);
        h.setName("Practice Java – Daily");
        h.setFrequency(HabitFrequency.DAILY);
        h.setTargetPerWeek(7);
        habitRepository.save(h);

        List<Task> todayTasks = taskRepository.findTodayTasks(u.getId(), LocalDate.now());
        assertThat(todayTasks).hasSize(1);
        assertThat(todayTasks.get(0).getTitle()).isEqualTo("Study Spring JPA");
        assertThat(habitRepository.findByUserIdOrderByCreatedAtAsc(u.getId())).hasSize(1);
    }
}
