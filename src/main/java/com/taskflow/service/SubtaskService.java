package com.taskflow.service;

import com.taskflow.dto.subtask.SubtaskRequest;
import com.taskflow.dto.subtask.SubtaskResponse;
import java.util.List;

public interface SubtaskService {

    List<SubtaskResponse> getForTask(Long userId, Long taskId);

    SubtaskResponse create(Long userId, Long taskId, SubtaskRequest request);

    SubtaskResponse update(Long userId, Long taskId, Long subtaskId, SubtaskRequest request);

    SubtaskResponse toggle(Long userId, Long taskId, Long subtaskId);

    void delete(Long userId, Long taskId, Long subtaskId);
}
