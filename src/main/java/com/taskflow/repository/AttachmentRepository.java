package com.taskflow.repository;

import com.taskflow.entity.Attachment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByTaskIdAndUserIdOrderByCreatedAtDesc(Long taskId, Long userId);

    Optional<Attachment> findByIdAndUserId(Long id, Long userId);

    Optional<Attachment> findByIdAndTaskIdAndUserId(Long id, Long taskId, Long userId);
}
