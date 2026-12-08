package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.service.ReminderService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskFlowModulesIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ReminderService reminderService;

    private MockHttpSession registerAndLogin(String username) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", "Test User",
                    "username", username,
                    "email", username + "@example.com",
                    "password", "StrongPass99!"
                ))))
            .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "usernameOrEmail", username,
                    "password", "StrongPass99!"
                ))))
            .andExpect(status().isOk())
            .andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    @Test
    void fullProductivityLifecycleWorks() throws Exception {
        MockHttpSession session = registerAndLogin("flow_tester");

        // Fetch seeded categories
        MvcResult catsRes = mockMvc.perform(get("/api/categories").session(session))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode cats = objectMapper.readTree(catsRes.getResponse().getContentAsString());
        long firstCatId = cats.get(0).get("id").asLong();
        long secondCatId = cats.get(1).get("id").asLong();

        // Validation check: dueDate before startDate fails with 400
        LocalDate today = LocalDate.now();
        mockMvc.perform(post("/api/tasks")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Invalid Date Range",
                    "startDate", today.plusDays(3).toString(),
                    "dueDate", today.toString()
                ))))
            .andExpect(status().isBadRequest());

        // Create recurring task with past reminder and dueDate = today
        MvcResult taskRes = mockMvc.perform(post("/api/tasks")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Complete Java Assignment",
                    "description", "OOP principles",
                    "categoryId", firstCatId,
                    "priority", "HIGH",
                    "status", "IN_PROGRESS",
                    "startDate", today.toString(),
                    "dueDate", today.toString(),
                    "reminderAt", LocalDateTime.now().minusMinutes(5).toString(),
                    "recurrenceType", "WEEKLY",
                    "recurrenceInterval", 1
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        long taskId = objectMapper.readTree(taskRes.getResponse().getContentAsString()).get("id").asLong();

        // Add 2 subtasks and complete 1 -> 50% progress
        MvcResult sub1Res = mockMvc.perform(post("/api/tasks/" + taskId + "/subtasks")
                .session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Inheritance"))))
            .andExpect(status().isCreated()).andReturn();
        long sub1Id = objectMapper.readTree(sub1Res.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/tasks/" + taskId + "/subtasks")
                .session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Polymorphism"))))
            .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/tasks/" + taskId + "/subtasks/" + sub1Id + "/toggle")
                .session(session).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completed").value(true));

        mockMvc.perform(get("/api/tasks/" + taskId).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subtaskTotal").value(2))
            .andExpect(jsonPath("$.subtaskCompleted").value(1))
            .andExpect(jsonPath("$.subtaskProgressPercent").value(50));

        // Category safe delete: PREVENT fails when task exists; MOVE succeeds
        mockMvc.perform(delete("/api/categories/" + firstCatId + "?mode=PREVENT")
                .session(session).with(csrf()))
            .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/categories/" + firstCatId + "?mode=MOVE&targetCategoryId=" + secondCatId)
                .session(session).with(csrf()))
            .andExpect(status().isOk());

        // Upload & download attachment
        MockMultipartFile file = new MockMultipartFile(
            "file", "notes.txt", "text/plain", "TaskFlow attachment".getBytes(StandardCharsets.UTF_8)
        );
        MvcResult attRes = mockMvc.perform(multipart("/api/tasks/" + taskId + "/attachments")
                .file(file).session(session).with(csrf()))
            .andExpect(status().isCreated())
            .andReturn();
        long attId = objectMapper.readTree(attRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/attachments/" + attId + "/download").session(session))
            .andExpect(status().isOk())
            .andExpect(content().string("TaskFlow attachment"));

        // Reminder scheduler creates notifications without duplicates on second run
        int dispatchedFirst = reminderService.processScheduledReminders();
        int dispatchedSecond = reminderService.processScheduledReminders();
        assertThat(dispatchedFirst).isGreaterThan(0);
        assertThat(dispatchedSecond).isZero();

        // Complete the recurring task -> spawns next week's occurrence & updates daily goal
        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                .session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Verify next recurring task exists in upcoming
        mockMvc.perform(get("/api/tasks/upcoming?days=14").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].title").value("Complete Java Assignment"));

        // Notes + Pomodoro + Daily Goal + Dashboard + Analytics
        mockMvc.perform(post("/api/notes")
                .session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Study Plan", "content", "Review OOP", "pinned", true, "taskId", taskId
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/pomodoro/sessions")
                .session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "taskId", taskId, "sessionType", "WORK", "durationMinutes", 25, "completed", true
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard/summary").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalTasks").value(2))
            .andExpect(jsonPath("$.completedTasks").value(1))
            .andExpect(jsonPath("$.dailyGoalCompleted").value(1));

        mockMvc.perform(get("/api/analytics/overview").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completedTasks").value(1))
            .andExpect(jsonPath("$.totalFocusMinutesThisWeek").value(25));

        // PDF & Excel exports
        MvcResult pdfRes = mockMvc.perform(get("/api/tasks/export/pdf").session(session))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(pdfRes.getResponse().getContentAsByteArray().length).isGreaterThan(500);

        MvcResult xlsxRes = mockMvc.perform(get("/api/tasks/export/excel").session(session))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(xlsxRes.getResponse().getContentAsByteArray().length).isGreaterThan(500);

        // Reset Pomodoro focus session history
        mockMvc.perform(delete("/api/pomodoro/sessions").session(session).with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/pomodoro/summary").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalWorkSessions").value(0))
            .andExpect(jsonPath("$.recentSessions.length()").value(0));

        // Clear Recent Activities
        mockMvc.perform(delete("/api/dashboard/activities").session(session).with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/activities").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        // Record & reset Stopwatch sessions
        mockMvc.perform(post("/api/stopwatch/sessions")
                .session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "taskId", taskId, "sessionType", "STOPWATCH", "durationMinutes", 2, "elapsedSeconds", 125, "completed", true
                ))))
            .andExpect(status().isCreated());
        mockMvc.perform(get("/api/stopwatch/summary").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalSessions").value(1))
            .andExpect(jsonPath("$.totalSeconds").value(125));
        mockMvc.perform(delete("/api/stopwatch/sessions").session(session).with(csrf()))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/stopwatch/summary").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalSessions").value(0));
    }
}
