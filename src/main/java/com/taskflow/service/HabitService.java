package com.taskflow.service;

import com.taskflow.dto.habit.HabitDashboardResponse;
import com.taskflow.dto.habit.HabitRequest;
import com.taskflow.dto.habit.HabitResponse;
import java.time.LocalDate;
import java.util.List;

public interface HabitService {

    HabitDashboardResponse getDashboard(Long userId);

    HabitResponse create(Long userId, HabitRequest request);

    HabitResponse update(Long userId, Long habitId, HabitRequest request);

    HabitResponse toggle(Long userId, Long habitId, LocalDate date);

    List<HabitResponse> seedStarterHabits(Long userId);

    void delete(Long userId, Long habitId);
}
