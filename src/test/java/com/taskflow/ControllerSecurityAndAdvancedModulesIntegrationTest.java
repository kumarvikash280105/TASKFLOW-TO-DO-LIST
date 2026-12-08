package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.security.RateLimitingFilter;
import java.nio.charset.StandardCharsets;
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
class ControllerSecurityAndAdvancedModulesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RateLimitingFilter rateLimitingFilter;

    private MockHttpSession registerAndLogin(String username, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", username + " Full",
                    "username", username,
                    "email", email,
                    "password", "Password123!"
                ))))
            .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "usernameOrEmail", username,
                    "password", "Password123!"
                ))))
            .andExpect(status().isOk())
            .andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    @Test
    void enforcesAuthCsrfUserIsolationSwaggerAiTeamsGamificationAndRateLimit() throws Exception {
        rateLimitingFilter.clearBuckets();

        // 1. Unauthenticated requests blocked with 401
        mockMvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/teams")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/ai/plans")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/gamification")).andExpect(status().isUnauthorized());

        // 2. Swagger OpenAPI JSON publicly accessible
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("TaskFlow Productivity Platform API"));

        MockHttpSession sessionA = registerAndLogin("user_alpha", "alpha@example.com");
        MockHttpSession sessionB = registerAndLogin("user_beta", "beta@example.com");

        // 3. CSRF token required on mutating requests
        mockMvc.perform(post("/api/tasks")
                .session(sessionA)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"No CSRF\"}"))
            .andExpect(status().isForbidden());

        // 4. User A creates Task & AI Study Plan -> User B cannot access or mutate them
        MvcResult taskARes = mockMvc.perform(post("/api/tasks")
                .session(sessionA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Alpha Secret Task", "priority", "HIGH"))))
            .andExpect(status().isCreated())
            .andReturn();
        long taskAId = objectMapper.readTree(taskARes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/" + taskAId).session(sessionB)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/tasks/" + taskAId).session(sessionB).with(csrf())).andExpect(status().isNotFound());

        // 5. AI Study Assistant end-to-end (generate -> toggle -> sync to tasks)
        MvcResult planRes = mockMvc.perform(post("/api/ai/plans/generate")
                .session(sessionA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "goalPrompt", "I want to prepare for my Java interview in 5 days",
                    "dailyHours", 2
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.items.length()").value(5))
            .andReturn();
        JsonNode planNode = objectMapper.readTree(planRes.getResponse().getContentAsString());
        long planId = planNode.get("id").asLong();
        long firstItemId = planNode.get("items").get(0).get("id").asLong();

        mockMvc.perform(post("/api/ai/plans/" + planId + "/items/" + firstItemId + "/toggle")
                .session(sessionA).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completedCount").value(1));

        mockMvc.perform(post("/api/ai/plans/" + planId + "/sync-tasks")
                .session(sessionA).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].syncedTaskId").isNumber());

        // Synced tasks appear chronologically (Day 1 first, Day 5 last) when sorted by dueDate asc
        mockMvc.perform(get("/api/tasks?search=Java&sortBy=dueDate&sortDir=asc&size=10").session(sessionA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].title").value(org.hamcrest.Matchers.containsString("Day 1:")))
            .andExpect(jsonPath("$.content[4].title").value(org.hamcrest.Matchers.containsString("Day 5:")));

        // User B cannot access or delete User A's study plan
        mockMvc.perform(delete("/api/ai/plans/" + planId).session(sessionB).with(csrf()))
            .andExpect(status().isNotFound());

        // 6. Team Collaboration Workspace (create -> isolation check -> invite member -> assign task -> comment -> file upload/validation)
        MvcResult teamRes = mockMvc.perform(post("/api/teams")
                .session(sessionA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "Core Platform Team", "description", "Sprint 1"))))
            .andExpect(status().isCreated())
            .andReturn();
        long teamId = objectMapper.readTree(teamRes.getResponse().getContentAsString()).get("id").asLong();

        // User B cannot create tasks in team before invite
        mockMvc.perform(post("/api/teams/" + teamId + "/tasks")
                .session(sessionB).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Unauthorized Task"))))
            .andExpect(status().isNotFound());

        // Invite User B
        MvcResult inviteRes = mockMvc.perform(post("/api/teams/" + teamId + "/invite")
                .session(sessionA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("usernameOrEmail", "user_beta"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.members.length()").value(2))
            .andReturn();
        long betaUserId = objectMapper.readTree(inviteRes.getResponse().getContentAsString())
            .get("members").get(1).get("userId").asLong();

        // User A assigns team task to User B, User B comments on it
        MvcResult ttRes = mockMvc.perform(post("/api/teams/" + teamId + "/tasks")
                .session(sessionA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Write Flyway Docs", "assigneeId", betaUserId, "priority", "HIGH"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        long ttId = objectMapper.readTree(ttRes.getResponse().getContentAsString())
            .get("tasks").get(0).get("id").asLong();

        mockMvc.perform(post("/api/teams/" + teamId + "/tasks/" + ttId + "/comments")
                .session(sessionB).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("content", "On it!"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tasks[0].comments[0].content").value("On it!"));

        // File upload validation via API (invalid .exe rejected, valid .txt accepted)
        MockMultipartFile badFile = new MockMultipartFile("file", "bad.exe", "application/octet-stream", "x".getBytes());
        mockMvc.perform(multipart("/api/teams/" + teamId + "/files").file(badFile).session(sessionA).with(csrf()))
            .andExpect(status().isBadRequest());

        MockMultipartFile okFile = new MockMultipartFile("file", "spec.txt", "text/plain", "Team Spec".getBytes(StandardCharsets.UTF_8));
        MvcResult upRes = mockMvc.perform(multipart("/api/teams/" + teamId + "/files").file(okFile).session(sessionB).with(csrf()))
            .andExpect(status().isCreated())
            .andReturn();
        long fileId = objectMapper.readTree(upRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/teams/" + teamId + "/files/" + fileId + "/download").session(sessionA))
            .andExpect(status().isOk());

        // 7. Gamification overview & weekly challenges
        mockMvc.perform(patch("/api/tasks/" + taskAId + "/status")
                .session(sessionA).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"COMPLETED\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/gamification").session(sessionA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalXp").value(org.hamcrest.Matchers.greaterThan(0)))
            .andExpect(jsonPath("$.weeklyChallenges.length()").value(3))
            .andExpect(jsonPath("$.unlockedBadgeCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // 8. Rate-Limit check header present
        MvcResult rateCheck = mockMvc.perform(get("/api/gamification").session(sessionA)).andReturn();
        assertThat(rateCheck.getResponse().getHeader("X-Rate-Limit-Remaining")).isNotNull();
    }
}
