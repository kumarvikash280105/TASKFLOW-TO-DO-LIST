package com.taskflow.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "study_plans",
    indexes = {
        @Index(name = "idx_study_plans_user", columnList = "user_id")
    }
)
public class StudyPlan extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_study_plans_user"))
    private User user;

    @Column(name = "goal_prompt", nullable = false, length = 500)
    private String goalPrompt;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "topic", nullable = false, length = 120)
    private String topic;

    @Column(name = "duration_days", nullable = false)
    private Integer durationDays = 14;

    @Column(name = "daily_hours", nullable = false)
    private Integer dailyHours = 2;

    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dayNumber ASC")
    private List<StudyPlanItem> items = new ArrayList<>();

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

    public String getGoalPrompt() {
        return goalPrompt;
    }

    public void setGoalPrompt(String goalPrompt) {
        this.goalPrompt = goalPrompt;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public Integer getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(Integer durationDays) {
        this.durationDays = durationDays;
    }

    public Integer getDailyHours() {
        return dailyHours;
    }

    public void setDailyHours(Integer dailyHours) {
        this.dailyHours = dailyHours;
    }

    public List<StudyPlanItem> getItems() {
        return items;
    }

    public void setItems(List<StudyPlanItem> items) {
        this.items = items;
    }
}
