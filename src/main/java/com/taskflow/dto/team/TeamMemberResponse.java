package com.taskflow.dto.team;

import com.taskflow.entity.enums.TeamRole;
import java.time.LocalDateTime;

public record TeamMemberResponse(
    Long userId,
    String fullName,
    String username,
    String email,
    TeamRole role,
    LocalDateTime joinedAt
) {}
