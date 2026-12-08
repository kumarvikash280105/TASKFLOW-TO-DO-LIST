package com.taskflow.dto.calendar;

public record CalendarFeedInfoResponse(
    String feedUrl,
    String googleSubscribeUrl,
    String exportIcsUrl
) {}
