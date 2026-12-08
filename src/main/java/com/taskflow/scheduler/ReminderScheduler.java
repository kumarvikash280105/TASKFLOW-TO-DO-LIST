package com.taskflow.scheduler;

import com.taskflow.service.ReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService reminderService;

    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Scheduled(fixedDelayString = "${taskflow.scheduler.reminder-fixed-delay-ms:60000}")
    public void checkReminders() {
        int count = reminderService.processScheduledReminders();
        if (count > 0) {
            log.info("ReminderScheduler dispatched {} notification(s).", count);
        }
    }
}
