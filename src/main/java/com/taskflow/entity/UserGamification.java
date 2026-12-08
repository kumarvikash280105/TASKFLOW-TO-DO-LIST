package com.taskflow.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "user_gamification",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_gamification_user", columnNames = {"user_id"})
    }
)
public class UserGamification extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_gamification_user"))
    private User user;

    @Column(name = "total_xp", nullable = false)
    private Integer totalXp = 0;

    @Column(name = "current_level", nullable = false)
    private Integer currentLevel = 1;

    @Column(name = "tasks_completed_count", nullable = false)
    private Integer tasksCompletedCount = 0;

    @Column(name = "goals_achieved_count", nullable = false)
    private Integer goalsAchievedCount = 0;

    @Column(name = "habit_checkins_count", nullable = false)
    private Integer habitCheckinsCount = 0;

    @Column(name = "focus_minutes_total", nullable = false)
    private Long focusMinutesTotal = 0L;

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

    public Integer getTotalXp() {
        return totalXp;
    }

    public void setTotalXp(Integer totalXp) {
        this.totalXp = totalXp;
    }

    public Integer getCurrentLevel() {
        return currentLevel;
    }

    public void setCurrentLevel(Integer currentLevel) {
        this.currentLevel = currentLevel;
    }

    public Integer getTasksCompletedCount() {
        return tasksCompletedCount;
    }

    public void setTasksCompletedCount(Integer tasksCompletedCount) {
        this.tasksCompletedCount = tasksCompletedCount;
    }

    public Integer getGoalsAchievedCount() {
        return goalsAchievedCount;
    }

    public void setGoalsAchievedCount(Integer goalsAchievedCount) {
        this.goalsAchievedCount = goalsAchievedCount;
    }

    public Integer getHabitCheckinsCount() {
        return habitCheckinsCount;
    }

    public void setHabitCheckinsCount(Integer habitCheckinsCount) {
        this.habitCheckinsCount = habitCheckinsCount;
    }

    public Long getFocusMinutesTotal() {
        return focusMinutesTotal;
    }

    public void setFocusMinutesTotal(Long focusMinutesTotal) {
        this.focusMinutesTotal = focusMinutesTotal;
    }
}
