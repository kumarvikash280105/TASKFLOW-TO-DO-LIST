# TaskFlow – Smart Personal To-Do List & Productivity Management System

TaskFlow is a full-stack personal task and productivity management web application built with **Java 21**, **Spring Boot 3**, **Spring Security**, **Spring Data JPA (Hibernate)**, **MySQL 8**, **Bootstrap 5**, and **Chart.js**.

Every registered user receives an isolated, private workspace with seeded categories, customizable preferences, scheduled reminders, analytics, daily goals, Pomodoro focus tracking, notes, file attachments, and PDF/Excel exports.

---

## 1. Technology Stack

- **Backend:** Java 21, Spring Boot 3.3.5, Spring Security (Session + CSRF + BCrypt), Spring Data JPA / Hibernate, Spring Scheduler, Bean Validation, JavaMailSender, Maven
- **Database:** MySQL 8 (production) · H2 in MySQL mode (`test` profile)
- **Exports & Storage:** OpenPDF (`1.3.39`), Apache POI (`5.3.0`), local disk storage with path traversal & extension validation
- **Frontend:** HTML5, CSS3, Vanilla JavaScript (ES6 modules), Bootstrap 5.3, Bootstrap Icons, Chart.js 4, Fetch API

---

## 2. Project Folder Structure

```text
├── docs/
│   └── schema.sql                 # MySQL 8 reference schema (12 tables)
├── src/
│   ├── main/
│   │   ├── java/com/taskflow/
│   │   │   ├── config/            # SecurityConfig, AppProperties
│   │   │   ├── controller/        # REST controllers (/api/**)
│   │   │   ├── dto/               # Request/Response DTOs with Bean Validation
│   │   │   ├── entity/            # 12 JPA entities + enums
│   │   │   ├── exception/         # GlobalExceptionHandler & typed exceptions
│   │   │   ├── mapper/            # Entity-to-DTO mappers
│   │   │   ├── notification/      # EmailNotificationService (JavaMailSender)
│   │   │   ├── repository/        # Spring Data JPA repositories
│   │   │   ├── scheduler/         # ReminderScheduler (@Scheduled)
│   │   │   ├── security/          # CustomUserDetailsService, SecurityUtils, CSRF handler
│   │   │   ├── service/           # Service interfaces & implementations
│   │   │   └── util/              # FileStorageUtil, MotivationalQuotes
│   │   └── resources/
│   │       ├── static/            # Frontend SPA (index.html, css/, js/)
│   │       └── application.yml
│   └── test/
│       ├── java/com/taskflow/     # Spring Boot integration & security tests
│       └── resources/
│           └── application-test.yml
├── .env.example                   # Sample environment variables (no real secrets)
├── .gitignore
├── pom.xml
└── README.md
```

---

## 3. Database Configuration & Schema

TaskFlow uses **12 relational tables** with foreign keys, unique constraints, cascade cleanup, and query indexes:

1. `users` – Account credentials (`BCrypt` password hash), timezone, password reset tokens
2. `categories` – User-owned task categories with custom color & icon (`UNIQUE(user_id, name)`)
3. `tasks` – Core tasks, status, priority, start/due dates, due time, recurrence, sort order, notes
4. `subtasks` – Checklist items linked to a parent task (`ON DELETE CASCADE`)
5. `reminders` – Scheduled custom/deadline reminders processed by Spring Scheduler
6. `notifications` – In-app notifications with `dedup_key` uniqueness per user to prevent duplicates
7. `notes` – Personal notes with pinning, color tint, and optional task link
8. `attachments` – Metadata for uploaded task files stored safely on disk
9. `daily_goals` – Per-day completion targets and achievement history (`UNIQUE(user_id, goal_date)`)
10. `pomodoro_sessions` – Recorded focus & break sessions optionally linked to tasks
11. `activity_logs` – Audit feed of recent creates, updates, completions, and goal milestones
12. `user_preferences` – Theme (`LIGHT`/`DARK`), default view, Pomodoro durations, reminder toggles

See [docs/schema.sql](docs/schema.sql) for the full MySQL 8 DDL. Hibernate `ddl-auto: update` is enabled by default in `application.yml` and `createDatabaseIfNotExist=true` is configured in the default JDBC URL.

---

## 4. Setup & Running Locally

### Prerequisites
- **Java 21 JDK**
- **Apache Maven 3.9+**
- **MySQL 8.0+**

### Step 1: Configure Environment Variables
Copy `.env.example` to `.env` (or export variables in your shell):

```bash
DB_URL=jdbc:mysql://localhost:3306/taskflow_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USERNAME=your_mysql_username
DB_PASSWORD=your_mysql_password
TASKFLOW_UPLOAD_DIR=./uploads
MAIL_ENABLED=false
```

### Step 2: Run Tests
Integration tests run automatically against an isolated H2 MySQL-mode database:

```bash
mvn test
```

### Step 3: Start the Application
Make sure MySQL 8 is running and environment variables are exported, then start Spring Boot:

```bash
mvn spring-boot:run
```

> **Quick Local Preview (without configuring MySQL credentials):**  
> Run with the `local` profile, which uses a persistent file-backed H2 database (`./data/taskflow`) in MySQL compatibility mode:
> ```bash
> mvn spring-boot:run -Dspring-boot.run.profiles=local
> ```

Open **http://localhost:8080** in your browser, register a new account, and start using TaskFlow.

---

## 5. REST API Overview

All private endpoints under `/api/**` require an authenticated HTTP session and enforce CSRF protection (`X-XSRF-TOKEN`) plus strict `userId` ownership verification via Spring Security.

### Authentication & Profile
- `GET  /api/auth/csrf` – Initialize CSRF cookie
- `GET  /api/auth/session` – Check current session state
- `POST /api/auth/register` – Register a new user (seeds default categories, preferences, goal)
- `POST /api/auth/login` – Authenticate and establish HTTP session
- `POST /api/auth/logout` – Invalidate HTTP session
- `POST /api/auth/forgot-password` – Issue time-limited reset token via email
- `POST /api/auth/reset-password` – Reset password using valid token
- `GET/PUT /api/profile` – Read or update profile details
- `PUT /api/profile/password` – Change password
- `GET/PUT /api/profile/preferences` – Manage theme, Pomodoro defaults, and reminder toggles

### Tasks, Subtasks & Attachments
- `GET    /api/tasks` – Paginated search, filter (`status`, `priority`, `categoryId`, `overdueOnly`, `dueFrom`, `dueTo`), and sorting
- `GET    /api/tasks/{id}` – Task details with subtasks & attachment count
- `POST   /api/tasks` – Create task (supports recurrence & reminder scheduling)
- `PUT    /api/tasks/{id}` – Update task
- `PATCH  /api/tasks/{id}/status` – Update status (spawns next occurrence for recurring tasks)
- `DELETE /api/tasks/{id}` – Delete task and clean up linked files
- `PUT    /api/tasks/reorder` – Persist drag-and-drop task order
- `GET    /api/tasks/today` · `/api/tasks/upcoming` · `/api/tasks/calendar`
- `GET    /api/tasks/export/pdf` · `/api/tasks/export/excel`
- `GET/POST/PUT/PATCH/DELETE /api/tasks/{taskId}/subtasks...`
- `GET/POST /api/tasks/{taskId}/attachments` · `GET /api/attachments/{id}/download` · `DELETE /api/attachments/{id}`

### Organization & Productivity
- `GET/POST/PUT/DELETE /api/categories` (supports `mode=PREVENT|MOVE|UNASSIGN|DELETE_TASKS`)
- `GET /api/dashboard/summary` · `/today` · `/upcoming` · `/activities`
- `GET /api/analytics/overview` · `/weekly` · `/monthly` · `/categories`
- `GET/POST/PUT/PATCH/DELETE /api/notes`
- `GET/POST/DELETE /api/reminders`
- `GET/PATCH/DELETE /api/notifications`
- `GET/PUT /api/goals/today` · `GET /api/goals/history`
- `GET /api/pomodoro/summary` · `POST /api/pomodoro/sessions`

---

## 6. Deployment Notes

1. Build the production executable JAR:
   ```bash
   mvn clean package
   ```
2. Run with production environment variables:
   ```bash
   java -jar target/taskflow-1.0.0.jar
   ```
3. Configure HTTPS at your reverse proxy (Nginx / Caddy / Cloud Load Balancer), set `MAIL_ENABLED=true` with valid SMTP credentials, and store `uploads/` on persistent volume storage.
