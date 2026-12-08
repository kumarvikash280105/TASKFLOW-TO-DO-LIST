package com.taskflow.service;

import com.taskflow.dto.task.TaskResponse;
import com.taskflow.dto.template.TaskTemplateRequest;
import com.taskflow.dto.template.TaskTemplateResponse;
import java.time.LocalDate;
import java.util.List;

public interface TaskTemplateService {

    List<TaskTemplateResponse> getAll(Long userId);

    TaskTemplateResponse create(Long userId, TaskTemplateRequest request);

    TaskTemplateResponse update(Long userId, Long templateId, TaskTemplateRequest request);

    void delete(Long userId, Long templateId);

    TaskResponse createTaskFromTemplate(Long userId, Long templateId, LocalDate dueDate);
}
