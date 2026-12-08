package com.taskflow.entity;

import com.taskflow.entity.enums.ThemeMode;
import jakarta.persistence.*;

@Entity
@Table(
    name = "user_preferences",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_preferences_user", columnNames = {"user_id"})
    }
)
public class UserPreference extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_user_preferences_user"))
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "theme", nullable = false, length = 20)
    private ThemeMode theme = ThemeMode.LIGHT;

    @Column(name = "default_daily_goal", nullable = false)
    private Integer defaultDailyGoal = 5;

    @Column(name = "pomodoro_work_minutes", nullable = false)
    private Integer pomodoroWorkMinutes = 25;

    @Column(name = "pomodoro_short_break_minutes", nullable = false)
    private Integer pomodoroShortBreakMinutes = 5;

    @Column(name = "pomodoro_long_break_minutes", nullable = false)
    private Integer pomodoroLongBreakMinutes = 15;

    @Column(name = "email_reminders_enabled", nullable = false)
    private boolean emailRemindersEnabled = true;

    @Column(name = "in_app_reminders_enabled", nullable = false)
    private boolean inAppRemindersEnabled = true;

    @Column(name = "motivational_quotes_enabled", nullable = false)
    private boolean motivationalQuotesEnabled = true;

    @Column(name = "default_view", nullable = false, length = 40)
    private String defaultView = "dashboard";

    @Column(name = "calendar_feed_token", unique = true, length = 80)
    private String calendarFeedToken;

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

    public ThemeMode getTheme() {
        return theme;
    }

    public void setTheme(ThemeMode theme) {
        this.theme = theme;
    }

    public Integer getDefaultDailyGoal() {
        return defaultDailyGoal;
    }

    public void setDefaultDailyGoal(Integer defaultDailyGoal) {
        this.defaultDailyGoal = defaultDailyGoal;
    }

    public Integer getPomodoroWorkMinutes() {
        return pomodoroWorkMinutes;
    }

    public void setPomodoroWorkMinutes(Integer pomodoroWorkMinutes) {
        this.pomodoroWorkMinutes = pomodoroWorkMinutes;
    }

    public Integer getPomodoroShortBreakMinutes() {
        return pomodoroShortBreakMinutes;
    }

    public void setPomodoroShortBreakMinutes(Integer pomodoroShortBreakMinutes) {
        this.pomodoroShortBreakMinutes = pomodoroShortBreakMinutes;
    }

    public Integer getPomodoroLongBreakMinutes() {
        return pomodoroLongBreakMinutes;
    }

    public void setPomodoroLongBreakMinutes(Integer pomodoroLongBreakMinutes) {
        this.pomodoroLongBreakMinutes = pomodoroLongBreakMinutes;
    }

    public boolean isEmailRemindersEnabled() {
        return emailRemindersEnabled;
    }

    public void setEmailRemindersEnabled(boolean emailRemindersEnabled) {
        this.emailRemindersEnabled = emailRemindersEnabled;
    }

    public boolean isInAppRemindersEnabled() {
        return inAppRemindersEnabled;
    }

    public void setInAppRemindersEnabled(boolean inAppRemindersEnabled) {
        this.inAppRemindersEnabled = inAppRemindersEnabled;
    }

    public boolean isMotivationalQuotesEnabled() {
        return motivationalQuotesEnabled;
    }

    public void setMotivationalQuotesEnabled(boolean motivationalQuotesEnabled) {
        this.motivationalQuotesEnabled = motivationalQuotesEnabled;
    }

    public String getDefaultView() {
        return defaultView;
    }

    public void setDefaultView(String defaultView) {
        this.defaultView = defaultView;
    }

    public String getCalendarFeedToken() {
        return calendarFeedToken;
    }

    public void setCalendarFeedToken(String calendarFeedToken) {
        this.calendarFeedToken = calendarFeedToken;
    }
}
