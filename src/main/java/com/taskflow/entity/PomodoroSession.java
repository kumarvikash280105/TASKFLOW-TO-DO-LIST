package com.taskflow.entity;

import com.taskflow.entity.enums.PomodoroSessionType;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "pomodoro_sessions",
    indexes = {
        @Index(name = "idx_pomodoro_user_started", columnList = "user_id, started_at")
    }
)
public class PomodoroSession extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_pomodoro_user"))
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id", foreignKey = @ForeignKey(name = "fk_pomodoro_task"))
    private Task task;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type", nullable = false, length = 20, columnDefinition = "VARCHAR(20)")
    private PomodoroSessionType sessionType = PomodoroSessionType.WORK;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes = 25;

    @Column(name = "elapsed_seconds")
    private Integer elapsedSeconds;

    @Column(name = "completed", nullable = false)
    private boolean completed = false;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Task getTask() {
        return task;
    }

    public void setTask(Task task) {
        this.task = task;
    }

    public PomodoroSessionType getSessionType() {
        return sessionType;
    }

    public void setSessionType(PomodoroSessionType sessionType) {
        this.sessionType = sessionType;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Integer getElapsedSeconds() {
        return elapsedSeconds;
    }

    public void setElapsedSeconds(Integer elapsedSeconds) {
        this.elapsedSeconds = elapsedSeconds;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }
}
