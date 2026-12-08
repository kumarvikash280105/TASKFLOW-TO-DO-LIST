package com.taskflow.service.impl;

import com.taskflow.config.AppProperties;
import com.taskflow.dto.calendar.CalendarFeedInfoResponse;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.UserPreference;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserPreferenceRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.CalendarIntegrationService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CalendarIntegrationServiceImpl implements CalendarIntegrationService {

    private static final DateTimeFormatter ICS_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ICS_DATETIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter ICS_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final TaskRepository taskRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final UserRepository userRepository;
    private final AppProperties appProperties;

    public CalendarIntegrationServiceImpl(
        TaskRepository taskRepository,
        UserPreferenceRepository userPreferenceRepository,
        UserRepository userRepository,
        AppProperties appProperties
    ) {
        this.taskRepository = taskRepository;
        this.userPreferenceRepository = userPreferenceRepository;
        this.userRepository = userRepository;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional(readOnly = true)
    public String exportUserTasksIcs(Long userId) {
        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId).stream()
            .filter(task -> task.getDueDate() != null && task.getStatus() != TaskStatus.CANCELLED)
            .toList();
        return buildIcsCalendar("TaskFlow Workspace Tasks", tasks);
    }

    @Override
    @Transactional(readOnly = true)
    public String exportTaskIcs(Long userId, Long taskId) {
        Task task = taskRepository.findByIdAndUserId(taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        return buildIcsCalendar("TaskFlow: " + task.getTitle(), List.of(task));
    }

    @Override
    @Transactional(readOnly = true)
    public String exportFeedIcsByToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ResourceNotFoundException("Calendar feed not found");
        }
        UserPreference pref = userPreferenceRepository.findByCalendarFeedToken(token.trim())
            .orElseThrow(() -> new ResourceNotFoundException("Calendar feed not found"));
        return exportUserTasksIcs(pref.getUser().getId());
    }

    @Override
    @Transactional
    public CalendarFeedInfoResponse getFeedInfo(Long userId) {
        UserPreference pref = getOrCreatePreference(userId);
        if (pref.getCalendarFeedToken() == null || pref.getCalendarFeedToken().isBlank()) {
            pref.setCalendarFeedToken(generateToken());
            pref = userPreferenceRepository.save(pref);
        }
        return toFeedInfoResponse(pref.getCalendarFeedToken());
    }

    @Override
    @Transactional
    public CalendarFeedInfoResponse regenerateFeedToken(Long userId) {
        UserPreference pref = getOrCreatePreference(userId);
        pref.setCalendarFeedToken(generateToken());
        pref = userPreferenceRepository.save(pref);
        return toFeedInfoResponse(pref.getCalendarFeedToken());
    }

    private UserPreference getOrCreatePreference(Long userId) {
        return userPreferenceRepository.findByUserId(userId)
            .orElseGet(() -> {
                User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
                UserPreference pref = new UserPreference();
                pref.setUser(user);
                pref.setCalendarFeedToken(generateToken());
                return userPreferenceRepository.save(pref);
            });
    }

    private CalendarFeedInfoResponse toFeedInfoResponse(String token) {
        String baseUrl = appProperties.getBaseUrl() != null
            ? appProperties.getBaseUrl().replaceAll("/+$", "")
            : "http://localhost:8080";
        String feedUrl = baseUrl + "/api/calendar/feed/" + token + ".ics";
        String googleSubscribeUrl = "https://calendar.google.com/calendar/render?cid="
            + URLEncoder.encode(feedUrl, StandardCharsets.UTF_8);
        String exportIcsUrl = baseUrl + "/api/calendar/export.ics";
        return new CalendarFeedInfoResponse(feedUrl, googleSubscribeUrl, exportIcsUrl);
    }

    private String generateToken() {
        byte[] bytes = new byte[30];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String buildIcsCalendar(String calendarName, List<Task> tasks) {
        StringBuilder sb = new StringBuilder();
        String dtStamp = LocalDateTime.now(ZoneOffset.UTC).format(ICS_UTC);
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//TaskFlow//Workspace Calendar 1.0//EN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:PUBLISH\r\n");
        sb.append("X-WR-CALNAME:").append(escapeIcsText(calendarName)).append("\r\n");

        for (Task task : tasks) {
            LocalDate dueDate = task.getDueDate() != null ? task.getDueDate() : LocalDate.now();
            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:task-").append(task.getId()).append("@taskflow.local\r\n");
            sb.append("DTSTAMP:").append(dtStamp).append("\r\n");

            if (task.getDueTime() != null) {
                LocalDateTime startDt = LocalDateTime.of(dueDate, task.getDueTime());
                LocalDateTime endDt = startDt.plusMinutes(60);
                sb.append("DTSTART:").append(startDt.format(ICS_DATETIME)).append("\r\n");
                sb.append("DTEND:").append(endDt.format(ICS_DATETIME)).append("\r\n");
            } else {
                sb.append("DTSTART;VALUE=DATE:").append(dueDate.format(ICS_DATE)).append("\r\n");
                sb.append("DTEND;VALUE=DATE:").append(dueDate.plusDays(1).format(ICS_DATE)).append("\r\n");
            }

            String summary = (task.getStatus() == TaskStatus.COMPLETED ? "[Done] " : "") + task.getTitle();
            sb.append("SUMMARY:").append(escapeIcsText(summary)).append("\r\n");

            StringBuilder desc = new StringBuilder();
            if (task.getDescription() != null && !task.getDescription().isBlank()) {
                desc.append(task.getDescription().trim()).append("\n\n");
            }
            desc.append("Priority: ").append(task.getPriority())
                .append(" | Status: ").append(task.getStatus());
            if (task.getCategory() != null) {
                desc.append(" | Category: ").append(task.getCategory().getName());
            }
            sb.append("DESCRIPTION:").append(escapeIcsText(desc.toString())).append("\r\n");
            sb.append("STATUS:")
                .append(task.getStatus() == TaskStatus.COMPLETED ? "COMPLETED" : "CONFIRMED")
                .append("\r\n");

            if (task.getRecurrenceType() != null && !"NONE".equals(task.getRecurrenceType().name())) {
                String rrule = "FREQ=" + task.getRecurrenceType().name();
                if (task.getRecurrenceEndDate() != null) {
                    LocalDateTime untilDt = LocalDateTime.of(task.getRecurrenceEndDate(), LocalTime.of(23, 59, 59));
                    rrule += ";UNTIL=" + untilDt.format(ICS_UTC);
                }
                sb.append("RRULE:").append(rrule).append("\r\n");
            }

            sb.append("END:VEVENT\r\n");
        }

        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    private String escapeIcsText(String value) {
        if (value == null) {
            return "";
        }
        return value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace("\r", "");
    }
}
