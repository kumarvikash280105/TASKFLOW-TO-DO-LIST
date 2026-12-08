package com.taskflow.service;

import com.taskflow.dto.notification.NotificationResponse;
import java.util.List;

public interface NotificationService {

    List<NotificationResponse> getNotifications(Long userId, boolean unreadOnly);

    long getUnreadCount(Long userId);

    NotificationResponse markAsRead(Long userId, Long notificationId);

    int markAllAsRead(Long userId);

    void delete(Long userId, Long notificationId);
}
