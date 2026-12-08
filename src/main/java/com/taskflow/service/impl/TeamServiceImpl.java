package com.taskflow.service.impl;

import com.taskflow.config.AppProperties;
import com.taskflow.dto.team.*;
import com.taskflow.entity.*;
import com.taskflow.entity.enums.*;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ConflictException;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.*;
import com.taskflow.service.TeamService;
import com.taskflow.util.FileStorageUtil;
import java.io.IOException;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class TeamServiceImpl implements TeamService {

    private static final Logger log = LoggerFactory.getLogger(TeamServiceImpl.class);
    private static final String INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TeamRepository teamRepository;
    private final TeamMemberRepository memberRepository;
    private final TeamTaskRepository teamTaskRepository;
    private final TeamCommentRepository commentRepository;
    private final TeamFileRepository teamFileRepository;
    private final UserRepository userRepository;
    private final AppProperties appProperties;

    public TeamServiceImpl(
        TeamRepository teamRepository,
        TeamMemberRepository memberRepository,
        TeamTaskRepository teamTaskRepository,
        TeamCommentRepository commentRepository,
        TeamFileRepository teamFileRepository,
        UserRepository userRepository,
        AppProperties appProperties
    ) {
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.teamTaskRepository = teamTaskRepository;
        this.commentRepository = commentRepository;
        this.teamFileRepository = teamFileRepository;
        this.userRepository = userRepository;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamResponse> getMyTeams(Long userId) {
        return memberRepository.findMembershipsWithTeamByUserId(userId).stream()
            .map(m -> toTeamResponse(m.getTeam(), userId))
            .toList();
    }

    @Override
    @Transactional
    public TeamResponse createTeam(Long userId, TeamRequest request) {
        User owner = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Team team = new Team();
        team.setOwner(owner);
        team.setName(request.name().trim());
        team.setDescription(request.description() != null ? request.description().trim() : null);
        team.setInviteCode(generateInviteCode());
        Team saved = teamRepository.save(team);

        TeamMember ownerMember = new TeamMember();
        ownerMember.setTeam(saved);
        ownerMember.setUser(owner);
        ownerMember.setRole(TeamRole.OWNER);
        ownerMember.setJoinedAt(LocalDateTime.now());
        memberRepository.save(ownerMember);

        log.info("Created team id={} name='{}' ownerId={}", saved.getId(), saved.getName(), userId);
        return toTeamResponse(saved, userId);
    }

    @Override
    @Transactional
    public TeamResponse joinByInviteCode(Long userId, String inviteCode) {
        if (inviteCode == null || inviteCode.isBlank()) {
            throw new BadRequestException("Invite code is required.");
        }
        Team team = teamRepository.findByInviteCode(inviteCode.trim().toUpperCase(Locale.ROOT))
            .orElseThrow(() -> new ResourceNotFoundException("Invalid team invite code."));
        if (memberRepository.existsByTeamIdAndUserId(team.getId(), userId)) {
            throw new ConflictException("You are already a member of this team.");
        }
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        TeamMember member = new TeamMember();
        member.setTeam(team);
        member.setUser(user);
        member.setRole(TeamRole.MEMBER);
        member.setJoinedAt(LocalDateTime.now());
        memberRepository.save(member);

        return toTeamResponse(team, userId);
    }

    @Override
    @Transactional
    public TeamResponse inviteMember(Long userId, Long teamId, TeamInviteRequest request) {
        Team team = requireMembership(teamId, userId);
        String key = request.usernameOrEmail().trim();
        User invited = userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(key, key)
            .orElseThrow(() -> new ResourceNotFoundException("No registered user found matching '" + key + "'."));

        if (memberRepository.existsByTeamIdAndUserId(teamId, invited.getId())) {
            throw new ConflictException(invited.getUsername() + " is already a member of this team.");
        }

        TeamMember member = new TeamMember();
        member.setTeam(team);
        member.setUser(invited);
        member.setRole(TeamRole.MEMBER);
        member.setJoinedAt(LocalDateTime.now());
        memberRepository.save(member);
        return toTeamResponse(team, userId);
    }

    @Override
    @Transactional
    public TeamResponse createTeamTask(Long userId, Long teamId, TeamTaskRequest request) {
        Team team = requireMembership(teamId, userId);
        User creator = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        User assignee = null;
        if (request.assigneeId() != null) {
            if (!memberRepository.existsByTeamIdAndUserId(teamId, request.assigneeId())) {
                throw new BadRequestException("Assignee must be a member of this team.");
            }
            assignee = userRepository.findById(request.assigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found."));
        }

        TeamTask task = new TeamTask();
        task.setTeam(team);
        task.setCreatedBy(creator);
        task.setAssignee(assignee);
        task.setTitle(request.title().trim());
        task.setDescription(request.description() != null ? request.description().trim() : null);
        task.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
        task.setStatus(request.status() != null ? request.status() : TaskStatus.PENDING);
        task.setDueDate(request.dueDate());
        teamTaskRepository.save(task);
        return toTeamResponse(team, userId);
    }

    @Override
    @Transactional
    public TeamResponse updateTeamTaskStatus(Long userId, Long teamId, Long taskId, String status) {
        Team team = requireMembership(teamId, userId);
        TeamTask task = teamTaskRepository.findByIdAndTeamId(taskId, teamId)
            .orElseThrow(() -> new ResourceNotFoundException("Team task not found."));
        try {
            task.setStatus(TaskStatus.valueOf(status.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid status value: " + status);
        }
        teamTaskRepository.save(task);
        return toTeamResponse(team, userId);
    }

    @Override
    @Transactional
    public TeamResponse addComment(Long userId, Long teamId, Long taskId, TeamCommentRequest request) {
        Team team = requireMembership(teamId, userId);
        TeamTask task = teamTaskRepository.findByIdAndTeamId(taskId, teamId)
            .orElseThrow(() -> new ResourceNotFoundException("Team task not found."));
        User author = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        TeamComment comment = new TeamComment();
        comment.setTeamTask(task);
        comment.setAuthor(author);
        comment.setContent(request.content().trim());
        commentRepository.save(comment);
        return toTeamResponse(team, userId);
    }

    @Override
    @Transactional
    public TeamFileResponse uploadTeamFile(Long userId, Long teamId, MultipartFile file) {
        Team team = requireMembership(teamId, userId);
        User uploader = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String cleanName = FileStorageUtil.sanitizeAndValidateFilename(
            file, appProperties.getStorage().getMaxFileSizeBytes()
        );
        try {
            String storedPath = FileStorageUtil.storeFile(
                file, appProperties.getStorage().getUploadDir(), userId, cleanName
            );
            TeamFile teamFile = new TeamFile();
            teamFile.setTeam(team);
            teamFile.setUploadedBy(uploader);
            teamFile.setOriginalFilename(cleanName);
            teamFile.setStoredFilename(Paths.get(storedPath).getFileName().toString());
            teamFile.setContentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
            teamFile.setFileSize(file.getSize());
            teamFile.setStoragePath(storedPath);
            TeamFile saved = teamFileRepository.save(teamFile);
            return new TeamFileResponse(
                saved.getId(),
                saved.getOriginalFilename(),
                saved.getContentType(),
                saved.getFileSize(),
                uploader.getFullName(),
                saved.getCreatedAt()
            );
        } catch (IOException ex) {
            throw new BadRequestException("Failed to store shared team file.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DownloadedTeamFile downloadTeamFile(Long userId, Long teamId, Long fileId) {
        requireMembership(teamId, userId);
        TeamFile file = teamFileRepository.findByIdAndTeamId(fileId, teamId)
            .orElseThrow(() -> new ResourceNotFoundException("Shared file not found."));
        try {
            Resource resource = FileStorageUtil.loadAsResource(
                file.getStoragePath(), appProperties.getStorage().getUploadDir()
            );
            return new DownloadedTeamFile(file.getOriginalFilename(), file.getContentType(), resource);
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Shared file is no longer available.");
        }
    }

    @Override
    @Transactional
    public void deleteTeam(Long userId, Long teamId) {
        Team team = teamRepository.findById(teamId)
            .orElseThrow(() -> new ResourceNotFoundException("Team not found."));
        if (!team.getOwner().getId().equals(userId)) {
            throw new BadRequestException("Only the team owner can delete the team.");
        }
        teamFileRepository.findByTeamIdOrderByCreatedAtDesc(teamId)
            .forEach(f -> FileStorageUtil.deleteIfExists(f.getStoragePath()));
        teamRepository.delete(team);
    }

    private Team requireMembership(Long teamId, Long userId) {
        if (!memberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ResourceNotFoundException("Team not found or access denied.");
        }
        return teamRepository.findById(teamId)
            .orElseThrow(() -> new ResourceNotFoundException("Team not found."));
    }

    private TeamResponse toTeamResponse(Team team, Long currentUserId) {
        List<TeamMemberResponse> memberDtos = memberRepository.findByTeamIdOrderByJoinedAtAsc(team.getId()).stream()
            .map(m -> new TeamMemberResponse(
                m.getUser().getId(),
                m.getUser().getFullName(),
                m.getUser().getUsername(),
                m.getUser().getEmail(),
                m.getRole(),
                m.getJoinedAt()
            ))
            .toList();

        List<TeamTaskResponse> taskDtos = teamTaskRepository.findByTeamIdOrderByCreatedAtDesc(team.getId()).stream()
            .map(t -> {
                List<TeamCommentResponse> commentDtos = commentRepository.findByTeamTaskIdOrderByCreatedAtAsc(t.getId()).stream()
                    .map(c -> new TeamCommentResponse(
                        c.getId(),
                        c.getAuthor().getId(),
                        c.getAuthor().getFullName(),
                        c.getContent(),
                        c.getCreatedAt()
                    ))
                    .toList();
                return new TeamTaskResponse(
                    t.getId(),
                    t.getTitle(),
                    t.getDescription(),
                    t.getStatus(),
                    t.getPriority(),
                    t.getDueDate(),
                    t.getAssignee() != null ? t.getAssignee().getId() : null,
                    t.getAssignee() != null ? t.getAssignee().getFullName() : null,
                    t.getCreatedBy().getFullName(),
                    t.getCreatedAt(),
                    commentDtos
                );
            })
            .toList();

        List<TeamFileResponse> fileDtos = teamFileRepository.findByTeamIdOrderByCreatedAtDesc(team.getId()).stream()
            .map(f -> new TeamFileResponse(
                f.getId(),
                f.getOriginalFilename(),
                f.getContentType(),
                f.getFileSize(),
                f.getUploadedBy().getFullName(),
                f.getCreatedAt()
            ))
            .toList();

        int completedCount = (int) taskDtos.stream().filter(t -> t.status() == TaskStatus.COMPLETED).count();
        return new TeamResponse(
            team.getId(),
            team.getName(),
            team.getDescription(),
            team.getInviteCode(),
            team.getOwner().getFullName(),
            team.getOwner().getId().equals(currentUserId),
            completedCount,
            taskDtos.size(),
            team.getCreatedAt(),
            memberDtos,
            taskDtos,
            fileDtos
        );
    }

    private String generateInviteCode() {
        StringBuilder sb = new StringBuilder("TF-");
        for (int i = 0; i < 6; i++) {
            sb.append(INVITE_CHARS.charAt(RANDOM.nextInt(INVITE_CHARS.length())));
        }
        return sb.toString();
    }
}
