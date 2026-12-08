package com.taskflow.service;

import com.taskflow.dto.team.*;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface TeamService {

    record DownloadedTeamFile(String originalFilename, String contentType, Resource resource) {}

    List<TeamResponse> getMyTeams(Long userId);

    TeamResponse createTeam(Long userId, TeamRequest request);

    TeamResponse joinByInviteCode(Long userId, String inviteCode);

    TeamResponse inviteMember(Long userId, Long teamId, TeamInviteRequest request);

    TeamResponse createTeamTask(Long userId, Long teamId, TeamTaskRequest request);

    TeamResponse updateTeamTaskStatus(Long userId, Long teamId, Long taskId, String status);

    TeamResponse addComment(Long userId, Long teamId, Long taskId, TeamCommentRequest request);

    TeamFileResponse uploadTeamFile(Long userId, Long teamId, MultipartFile file);

    DownloadedTeamFile downloadTeamFile(Long userId, Long teamId, Long fileId);

    void deleteTeam(Long userId, Long teamId);
}
