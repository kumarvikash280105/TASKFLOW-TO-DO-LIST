package com.taskflow.service.impl;

import com.taskflow.dto.subtask.SubtaskRequest;
import com.taskflow.dto.task.TaskRequest;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.dto.template.TaskTemplateRequest;
import com.taskflow.dto.template.TaskTemplateResponse;
import com.taskflow.entity.Category;
import com.taskflow.entity.TaskTemplate;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.RecurrenceType;
import com.taskflow.entity.enums.TaskPriority;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.repository.CategoryRepository;
import com.taskflow.repository.TaskTemplateRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.SubtaskService;
import com.taskflow.service.TaskService;
import com.taskflow.service.TaskTemplateService;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskTemplateServiceImpl implements TaskTemplateService {

    private final TaskTemplateRepository templateRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final TaskService taskService;
    private final SubtaskService subtaskService;

    public TaskTemplateServiceImpl(
        TaskTemplateRepository templateRepository,
        CategoryRepository categoryRepository,
        UserRepository userRepository,
        TaskService taskService,
        SubtaskService subtaskService
    ) {
        this.templateRepository = templateRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.taskService = taskService;
        this.subtaskService = subtaskService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskTemplateResponse> getAll(Long userId) {
        return templateRepository.findByUserIdOrderByNameAsc(userId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Override
    @Transactional
    public TaskTemplateResponse create(Long userId, TaskTemplateRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        TaskTemplate template = new TaskTemplate();
        template.setUser(user);
        applyFields(userId, template, request);
        return toResponse(templateRepository.save(template));
    }

    @Override
    @Transactional
    public TaskTemplateResponse update(Long userId, Long templateId, TaskTemplateRequest request) {
        TaskTemplate template = templateRepository.findByIdAndUserId(templateId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task template not found."));
        applyFields(userId, template, request);
        return toResponse(templateRepository.save(template));
    }

    @Override
    @Transactional
    public void delete(Long userId, Long templateId) {
        TaskTemplate template = templateRepository.findByIdAndUserId(templateId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task template not found."));
        templateRepository.delete(template);
    }

    @Override
    @Transactional
    public TaskResponse createTaskFromTemplate(Long userId, Long templateId, LocalDate dueDate) {
        TaskTemplate t = templateRepository.findByIdAndUserId(templateId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task template not found."));

        TaskRequest req = new TaskRequest(
            t.getTitle(),
            t.getDescription(),
            t.getCategory() != null ? t.getCategory().getId() : null,
            t.getPriority(),
            TaskStatus.PENDING,
            LocalDate.now(),
            dueDate != null ? dueDate : LocalDate.now(),
            null,
            null,
            t.getNotes(),
            t.getRecurrenceType(),
            t.getRecurrenceInterval(),
            null,
            null
        );

        TaskResponse created = taskService.create(userId, req);
        List<String> subtasks = parseSubtasks(t.getDefaultSubtasks());
        for (int i = 0; i < subtasks.size(); i++) {
            subtaskService.create(userId, created.id(), new SubtaskRequest(subtasks.get(i), false, i));
        }
        return taskService.getById(userId, created.id());
    }

    private void applyFields(Long userId, TaskTemplate template, TaskTemplateRequest request) {
        template.setName(request.name().trim());
        template.setTitle(request.title().trim());
        template.setDescription(request.description() != null ? request.description().trim() : null);
        template.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
        template.setRecurrenceType(request.recurrenceType() != null ? request.recurrenceType() : RecurrenceType.NONE);
        template.setRecurrenceInterval(request.recurrenceInterval() != null ? request.recurrenceInterval() : 1);
        template.setNotes(request.notes() != null ? request.notes().trim() : null);

        if (request.categoryId() != null) {
            Category cat = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Selected category not found."));
            template.setCategory(cat);
        } else {
            template.setCategory(null);
        }

        if (request.defaultSubtasks() != null) {
            String joined = request.defaultSubtasks().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining("\n"));
            template.setDefaultSubtasks(joined);
        } else {
            template.setDefaultSubtasks("");
        }
    }

    private List<String> parseSubtasks(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split("\\r?\\n"))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
    }

    private TaskTemplateResponse toResponse(TaskTemplate t) {
        Category c = t.getCategory();
        return new TaskTemplateResponse(
            t.getId(),
            t.getName(),
            t.getTitle(),
            t.getDescription(),
            c != null ? c.getId() : null,
            c != null ? c.getName() : null,
            c != null ? c.getColor() : null,
            t.getPriority(),
            t.getRecurrenceType(),
            t.getRecurrenceInterval(),
            t.getNotes(),
            parseSubtasks(t.getDefaultSubtasks()),
            t.getCreatedAt()
        );
    }
}
