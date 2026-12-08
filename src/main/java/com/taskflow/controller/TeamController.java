package com.taskflow.controller;

import com.taskflow.dto.common.MessageResponse;
import com.taskflow.dto.team.*;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.TeamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/teams")
@Tag(name = "Team Collaboration", description = "Create teams, invite members, assign shared tasks, comment, and share files")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping
    @Operation(summary = "List all teams the current user belongs to")
    public ResponseEntity<List<TeamResponse>> getMyTeams() {
        return ResponseEntity.ok(teamService.getMyTeams(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping
    @Operation(summary = "Create a new collaborative team workspace")
    public ResponseEntity<TeamResponse> createTeam(@Valid @RequestBody TeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(teamService.createTeam(SecurityUtils.getCurrentUserId(), request));
    }

    @PostMapping("/join")
    @Operation(summary = "Join an existing team using an invite code")
    public ResponseEntity<TeamResponse> joinByCode(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(teamService.joinByInviteCode(SecurityUtils.getCurrentUserId(), body.get("inviteCode")));
    }

    @PostMapping("/{teamId}/invite")
    @Operation(summary = "Invite a registered user by username or email")
    public ResponseEntity<TeamResponse> inviteMember(
        @PathVariable Long teamId,
        @Valid @RequestBody TeamInviteRequest request
    ) {
        return ResponseEntity.ok(teamService.inviteMember(SecurityUtils.getCurrentUserId(), teamId, request));
    }

    @PostMapping("/{teamId}/tasks")
    @Operation(summary = "Create and optionally assign a shared team task")
    public ResponseEntity<TeamResponse> createTeamTask(
        @PathVariable Long teamId,
        @Valid @RequestBody TeamTaskRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(teamService.createTeamTask(SecurityUtils.getCurrentUserId(), teamId, request));
    }

    @PatchMapping("/{teamId}/tasks/{taskId}/status")
    @Operation(summary = "Update status of a shared team task")
    public ResponseEntity<TeamResponse> updateTaskStatus(
        @PathVariable Long teamId,
        @PathVariable Long taskId,
        @RequestBody Map<String, String> body
    ) {
        return ResponseEntity.ok(
            teamService.updateTeamTaskStatus(SecurityUtils.getCurrentUserId(), teamId, taskId, body.get("status"))
        );
    }

    @PostMapping("/{teamId}/tasks/{taskId}/comments")
    @Operation(summary = "Add a comment to a shared team task")
    public ResponseEntity<TeamResponse> addComment(
        @PathVariable Long teamId,
        @PathVariable Long taskId,
        @Valid @RequestBody TeamCommentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(teamService.addComment(SecurityUtils.getCurrentUserId(), teamId, taskId, request));
    }

    @PostMapping("/{teamId}/files")
    @Operation(summary = "Share a validated file inside a team workspace")
    public ResponseEntity<TeamFileResponse> uploadFile(
        @PathVariable Long teamId,
        @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(teamService.uploadTeamFile(SecurityUtils.getCurrentUserId(), teamId, file));
    }

    @GetMapping("/{teamId}/files/{fileId}/download")
    @Operation(summary = "Download a shared team file")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long teamId, @PathVariable Long fileId) {
        TeamService.DownloadedTeamFile dl = teamService.downloadTeamFile(SecurityUtils.getCurrentUserId(), teamId, fileId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(dl.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dl.originalFilename() + "\"")
            .body(dl.resource());
    }

    @DeleteMapping("/{teamId}")
    @Operation(summary = "Delete a team (owner only)")
    public ResponseEntity<MessageResponse> deleteTeam(@PathVariable Long teamId) {
        teamService.deleteTeam(SecurityUtils.getCurrentUserId(), teamId);
        return ResponseEntity.ok(new MessageResponse("Team deleted."));
    }
}
