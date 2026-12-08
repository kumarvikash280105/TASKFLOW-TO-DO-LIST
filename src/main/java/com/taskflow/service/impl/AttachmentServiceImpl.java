package com.taskflow.service.impl;

import com.taskflow.config.AppProperties;
import com.taskflow.dto.attachment.AttachmentResponse;
import com.taskflow.entity.Attachment;
import com.taskflow.entity.Task;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.AttachmentRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.service.AttachmentService;
import com.taskflow.util.FileStorageUtil;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentServiceImpl implements AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final TaskRepository taskRepository;
    private final AppProperties appProperties;

    public AttachmentServiceImpl(
        AttachmentRepository attachmentRepository,
        TaskRepository taskRepository,
        AppProperties appProperties
    ) {
        this.attachmentRepository = attachmentRepository;
        this.taskRepository = taskRepository;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentResponse> listForTask(Long userId, Long taskId) {
        taskRepository.findByIdAndUserId(taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        return attachmentRepository.findByTaskIdAndUserIdOrderByCreatedAtDesc(taskId, userId).stream()
            .map(TaskFlowMapper::toAttachmentResponse)
            .toList();
    }

    @Override
    @Transactional
    public AttachmentResponse upload(Long userId, Long taskId, MultipartFile file) {
        Task task = taskRepository.findByIdAndUserId(taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found."));

        String cleanFilename = FileStorageUtil.sanitizeAndValidateFilename(
            file, appProperties.getStorage().getMaxFileSizeBytes()
        );

        try {
            String storedPath = FileStorageUtil.storeFile(
                file, appProperties.getStorage().getUploadDir(), userId, cleanFilename
            );

            Attachment attachment = new Attachment();
            attachment.setTask(task);
            attachment.setUser(task.getUser());
            attachment.setOriginalFilename(cleanFilename);
            attachment.setStoredFilename(Paths.get(storedPath).getFileName().toString());
            attachment.setContentType(
                file.getContentType() != null ? file.getContentType() : "application/octet-stream"
            );
            attachment.setFileSize(file.getSize());
            attachment.setStoragePath(storedPath);

            return TaskFlowMapper.toAttachmentResponse(attachmentRepository.save(attachment));
        } catch (IOException ex) {
            throw new BadRequestException("Failed to store uploaded file: " + ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DownloadedAttachment download(Long userId, Long attachmentId) {
        Attachment attachment = attachmentRepository.findByIdAndUserId(attachmentId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Attachment not found."));
        try {
            Resource resource = FileStorageUtil.loadAsResource(
                attachment.getStoragePath(), appProperties.getStorage().getUploadDir()
            );
            return new DownloadedAttachment(resource, attachment.getOriginalFilename(), attachment.getContentType());
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Attachment file is unavailable.");
        }
    }

    @Override
    @Transactional
    public void delete(Long userId, Long attachmentId) {
        Attachment attachment = attachmentRepository.findByIdAndUserId(attachmentId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Attachment not found."));
        String path = attachment.getStoragePath();
        attachmentRepository.delete(attachment);
        FileStorageUtil.deleteIfExists(path);
    }
}
