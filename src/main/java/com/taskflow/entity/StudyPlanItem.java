package com.taskflow.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(
    name = "study_plan_items",
    indexes = {
        @Index(name = "idx_plan_items_plan_day", columnList = "plan_id, day_number")
    }
)
public class StudyPlanItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false, foreignKey = @ForeignKey(name = "fk_plan_items_plan"))
    private StudyPlan plan;

    @Column(name = "day_number", nullable = false)
    private Integer dayNumber;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(name = "topic", nullable = false, length = 180)
    private String topic;

    @Column(name = "daily_task", nullable = false, length = 250)
    private String dailyTask;

    @Column(name = "focus_minutes", nullable = false)
    private Integer focusMinutes = 60;

    @Column(name = "completed", nullable = false)
    private boolean completed = false;

    @Column(name = "synced_task_id")
    private Long syncedTaskId;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public StudyPlan getPlan() {
        return plan;
    }

    public void setPlan(StudyPlan plan) {
        this.plan = plan;
    }

    public Integer getDayNumber() {
        return dayNumber;
    }

    public void setDayNumber(Integer dayNumber) {
        this.dayNumber = dayNumber;
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public String getDailyTask() {
        return dailyTask;
    }

    public void setDailyTask(String dailyTask) {
        this.dailyTask = dailyTask;
    }

    public Integer getFocusMinutes() {
        return focusMinutes;
    }

    public void setFocusMinutes(Integer focusMinutes) {
        this.focusMinutes = focusMinutes;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public Long getSyncedTaskId() {
        return syncedTaskId;
    }

    public void setSyncedTaskId(Long syncedTaskId) {
        this.syncedTaskId = syncedTaskId;
    }
}
