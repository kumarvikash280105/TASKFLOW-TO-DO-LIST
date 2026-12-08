package com.taskflow.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "TaskFlow Productivity Platform API",
        version = "1.0.0",
        description = "REST API documentation for TaskFlow: Tasks, Kanban, Weekly Planner, Habits, Templates, Google Calendar ICS Sync, AI Study Assistant, Team Collaboration, and Gamification.",
        contact = @Contact(name = "TaskFlow Engineering", email = "support@taskflow.app"),
        license = @License(name = "MIT License")
    ),
    servers = {
        @Server(url = "/", description = "Current Server")
    }
)
public class OpenApiConfig {
}
