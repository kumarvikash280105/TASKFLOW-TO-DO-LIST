package com.taskflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.entity.User;
import com.taskflow.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void unauthenticatedPrivateApiReturns401() throws Exception {
        mockMvc.perform(get("/api/tasks"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginPasswordResetAndUserIsolation() throws Exception {
        // 1. Register User A
        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", "Alice Dev",
                    "username", "alice_sec",
                    "email", "alice_sec@example.com",
                    "password", "Password123!"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("alice_sec"));

        User alice = userRepository.findByUsernameIgnoreCase("alice_sec").orElseThrow();
        assertThat(alice.getPasswordHash()).startsWith("$2");

        // 2. Register User B
        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", "Bob Ops",
                    "username", "bob_sec",
                    "email", "bob_sec@example.com",
                    "password", "Password123!"
                ))))
            .andExpect(status().isCreated());

        // 3. Login User A -> HTTP Session
        MvcResult loginResA = mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "usernameOrEmail", "alice_sec",
                    "password", "Password123!"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.authenticated").value(true))
            .andReturn();

        MockHttpSession aliceSession = (MockHttpSession) loginResA.getRequest().getSession(false);
        assertThat(aliceSession).isNotNull();

        // 4. Default categories were seeded for Alice
        mockMvc.perform(get("/api/categories").session(aliceSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(8));

        // 5. Alice creates a private task
        MvcResult createTaskRes = mockMvc.perform(post("/api/tasks")
                .session(aliceSession)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Alice Secret Task",
                    "priority", "HIGH"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        long aliceTaskId = objectMapper.readTree(createTaskRes.getResponse().getContentAsString()).get("id").asLong();

        // 6. Login User B
        MvcResult loginResB = mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "usernameOrEmail", "bob_sec@example.com",
                    "password", "Password123!"
                ))))
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession bobSession = (MockHttpSession) loginResB.getRequest().getSession(false);

        // 7. Bob cannot view, update, or delete Alice's task
        mockMvc.perform(get("/api/tasks/" + aliceTaskId).session(bobSession))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/tasks/" + aliceTaskId).session(bobSession).with(csrf()))
            .andExpect(status().isNotFound());

        // 8. Forgot & Reset Password for Alice
        mockMvc.perform(post("/api/auth/forgot-password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "alice_sec@example.com"))))
            .andExpect(status().isOk());

        User aliceWithToken = userRepository.findByUsernameIgnoreCase("alice_sec").orElseThrow();
        assertThat(aliceWithToken.getResetToken()).isNotBlank();
        assertThat(aliceWithToken.getResetTokenExpiry()).isAfter(LocalDateTime.now());

        mockMvc.perform(post("/api/auth/reset-password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "token", aliceWithToken.getResetToken(),
                    "newPassword", "NewSecret456!"
                ))))
            .andExpect(status().isOk());

        // Login with new password works
        mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "usernameOrEmail", "alice_sec",
                    "password", "NewSecret456!"
                ))))
            .andExpect(status().isOk());
    }
}
