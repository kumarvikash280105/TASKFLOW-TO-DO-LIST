package com.taskflow.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(
    name = "daily_goals",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_daily_goals_user_date", columnNames = {"user_id", "goal_date"})
    },
    indexes = {
        @Index(name = "idx_daily_goals_user_date", columnList = "user_id, goal_date")
    }
)
public class DailyGoal extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_daily_goals_user"))
    private User user;

    @Column(name = "goal_date", nullable = false)
    private LocalDate goalDate;

    @Column(name = "target_count", nullable = false)
    private Integer targetCount = 5;

    @Column(name = "completed_count", nullable = false)
    private Integer completedCount = 0;

    @Column(name = "achieved", nullable = false)
    private boolean achieved = false;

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

    public LocalDate getGoalDate() {
        return goalDate;
    }

    public void setGoalDate(LocalDate goalDate) {
        this.goalDate = goalDate;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public void setTargetCount(Integer targetCount) {
        this.targetCount = targetCount;
    }

    public Integer getCompletedCount() {
        return completedCount;
    }

    public void setCompletedCount(Integer completedCount) {
        this.completedCount = completedCount;
    }

    public boolean isAchieved() {
        return achieved;
    }

    public void setAchieved(boolean achieved) {
        this.achieved = achieved;
    }
}
