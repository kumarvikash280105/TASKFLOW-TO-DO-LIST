-- V2: Habit Tracker, Task Templates, Recurrence Cap, and Calendar Feed Token

ALTER TABLE tasks ADD COLUMN recurrence_end_date DATE;
ALTER TABLE user_preferences ADD COLUMN calendar_feed_token VARCHAR(80);
ALTER TABLE user_preferences ADD CONSTRAINT uk_user_preferences_calendar_token UNIQUE (calendar_feed_token);

CREATE TABLE IF NOT EXISTS habits (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(300),
    frequency VARCHAR(20) NOT NULL DEFAULT 'DAILY',
    target_per_week INT NOT NULL DEFAULT 7,
    color VARCHAR(20) NOT NULL DEFAULT '#10b981',
    icon VARCHAR(50) NOT NULL DEFAULT 'bi-check2-circle',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_habits_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_habits_user (user_id)
);

CREATE TABLE IF NOT EXISTS habit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    habit_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    log_date DATE NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_habit_logs_habit_date UNIQUE (habit_id, log_date),
    CONSTRAINT fk_habit_logs_habit FOREIGN KEY (habit_id) REFERENCES habits (id) ON DELETE CASCADE,
    CONSTRAINT fk_habit_logs_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_habit_logs_user_date (user_id, log_date)
);

CREATE TABLE IF NOT EXISTS task_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category_id BIGINT,
    name VARCHAR(120) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    recurrence_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    recurrence_interval INT NOT NULL DEFAULT 1,
    notes TEXT,
    default_subtasks TEXT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_task_templates_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_templates_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL,
    INDEX idx_task_templates_user (user_id)
);
