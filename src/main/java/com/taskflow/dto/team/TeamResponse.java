package com.taskflow.dto.team;

import java.time.LocalDateTime;
import java.util.List;

public record TeamResponse(
    Long id,
    String name,
    String description,
    String inviteCode,
    String ownerName,
    boolean owner,
    int completedTasks,
    int totalTasks,
    LocalDateTime createdAt,
    List<TeamMemberResponse> members,
    List<TeamTaskResponse> tasks,
    List<TeamFileResponse> files
) {}
