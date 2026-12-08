package com.taskflow.service;

import com.taskflow.dto.task.TaskResponse;
import java.util.List;

public interface ExportService {

    byte[] exportTasksToPdf(String userFullName, List<TaskResponse> tasks);

    byte[] exportTasksToExcel(List<TaskResponse> tasks);
}
