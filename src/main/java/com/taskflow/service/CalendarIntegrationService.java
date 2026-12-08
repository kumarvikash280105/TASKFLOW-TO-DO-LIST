package com.taskflow.service;

import com.taskflow.dto.calendar.CalendarFeedInfoResponse;

public interface CalendarIntegrationService {

    String exportUserTasksIcs(Long userId);

    String exportTaskIcs(Long userId, Long taskId);

    String exportFeedIcsByToken(String token);

    CalendarFeedInfoResponse getFeedInfo(Long userId);

    CalendarFeedInfoResponse regenerateFeedToken(Long userId);
}
