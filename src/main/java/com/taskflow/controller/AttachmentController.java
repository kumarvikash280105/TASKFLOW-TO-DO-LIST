package com.taskflow.controller;

import com.taskflow.dto.attachment.AttachmentResponse;
import com.taskflow.dto.common.MessageResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.AttachmentService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @GetMapping("/tasks/{taskId}/attachments")
    public ResponseEntity<List<AttachmentResponse>> list(@PathVariable Long taskId) {
        return ResponseEntity.ok(attachmentService.listForTask(SecurityUtils.getCurrentUserId(), taskId));
    }

    @PostMapping("/tasks/{taskId}/attachments")
    public ResponseEntity<AttachmentResponse> upload(
        @PathVariable Long taskId,
        @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(attachmentService.upload(SecurityUtils.getCurrentUserId(), taskId, file));
    }

    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long attachmentId) {
        AttachmentService.DownloadedAttachment file =
            attachmentService.download(SecurityUtils.getCurrentUserId(), attachmentId);
        String encodedName = URLEncoder.encode(file.originalFilename(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName)
            .body(file.resource());
    }

    @DeleteMapping("/attachments/{attachmentId}")
    public ResponseEntity<MessageResponse> delete(@PathVariable Long attachmentId) {
        attachmentService.delete(SecurityUtils.getCurrentUserId(), attachmentId);
        return ResponseEntity.ok(new MessageResponse("Attachment deleted."));
    }
}
