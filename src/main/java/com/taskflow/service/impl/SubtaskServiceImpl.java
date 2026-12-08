package com.taskflow.service.impl;

import com.taskflow.dto.subtask.SubtaskRequest;
import com.taskflow.dto.subtask.SubtaskResponse;
import com.taskflow.entity.Subtask;
import com.taskflow.entity.Task;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.SubtaskRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.service.SubtaskService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubtaskServiceImpl implements SubtaskService {

    private final SubtaskRepository subtaskRepository;
    private final TaskRepository taskRepository;

    public SubtaskServiceImpl(SubtaskRepository subtaskRepository, TaskRepository taskRepository) {
        this.subtaskRepository = subtaskRepository;
        this.taskRepository = taskRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubtaskResponse> getForTask(Long userId, Long taskId) {
        verifyTaskOwnership(userId, taskId);
        return subtaskRepository.findByTaskIdOrderBySortOrderAscIdAsc(taskId).stream()
            .map(TaskFlowMapper::toSubtaskResponse)
            .toList();
    }

    @Override
    @Transactional
    public SubtaskResponse create(Long userId, Long taskId, SubtaskRequest request) {
        Task task = verifyTaskOwnership(userId, taskId);
        long count = subtaskRepository.countByTaskId(taskId);

        Subtask subtask = new Subtask();
        subtask.setTask(task);
        subtask.setTitle(request.title().trim());
        subtask.setCompleted(Boolean.TRUE.equals(request.completed()));
        subtask.setSortOrder(request.sortOrder() != null ? request.sortOrder() : (int) count);

        return TaskFlowMapper.toSubtaskResponse(subtaskRepository.save(subtask));
    }

    @Override
    @Transactional
    public SubtaskResponse update(Long userId, Long taskId, Long subtaskId, SubtaskRequest request) {
        Subtask subtask = subtaskRepository.findByIdAndTaskIdAndTaskUserId(subtaskId, taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Subtask not found."));

        subtask.setTitle(request.title().trim());
        if (request.completed() != null) {
            subtask.setCompleted(request.completed());
        }
        if (request.sortOrder() != null) {
            subtask.setSortOrder(request.sortOrder());
        }

        return TaskFlowMapper.toSubtaskResponse(subtaskRepository.save(subtask));
    }

    @Override
    @Transactional
    public SubtaskResponse toggle(Long userId, Long taskId, Long subtaskId) {
        Subtask subtask = subtaskRepository.findByIdAndTaskIdAndTaskUserId(subtaskId, taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Subtask not found."));
        subtask.setCompleted(!subtask.isCompleted());
        return TaskFlowMapper.toSubtaskResponse(subtaskRepository.save(subtask));
    }

    @Override
    @Transactional
    public void delete(Long userId, Long taskId, Long subtaskId) {
        Subtask subtask = subtaskRepository.findByIdAndTaskIdAndTaskUserId(subtaskId, taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Subtask not found."));
        subtaskRepository.delete(subtask);
    }

    private Task verifyTaskOwnership(Long userId, Long taskId) {
        return taskRepository.findByIdAndUserId(taskId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found."));
    }
}
