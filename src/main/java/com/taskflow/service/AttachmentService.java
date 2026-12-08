package com.taskflow.service;

import com.taskflow.dto.attachment.AttachmentResponse;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface AttachmentService {

    record DownloadedAttachment(Resource resource, String originalFilename, String contentType) {}

    List<AttachmentResponse> listForTask(Long userId, Long taskId);

    AttachmentResponse upload(Long userId, Long taskId, MultipartFile file);

    DownloadedAttachment download(Long userId, Long attachmentId);

    void delete(Long userId, Long attachmentId);
}
