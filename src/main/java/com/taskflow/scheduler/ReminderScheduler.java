package com.taskflow.scheduler;

import com.taskflow.service.ReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService reminderService;
    private final CacheManager cacheManager;

    public ReminderScheduler(ReminderService reminderService, CacheManager cacheManager) {
        this.reminderService = reminderService;
        this.cacheManager = cacheManager;
    }

    @Scheduled(fixedDelayString = "${taskflow.scheduler.reminder-fixed-delay-ms:60000}")
    public void checkReminders() {
        int count = reminderService.processScheduledReminders();
        if (count > 0) {
            log.info("ReminderScheduler dispatched {} notification(s).", count);
        }
    }

    @Scheduled(cron = "0 0 * * * *")
    public void refreshHourlyWorkspaceCaches() {
        cacheManager.getCacheNames().forEach(name -> {
            var cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
        log.debug("Hourly scheduled cache refresh completed across {} cache(s).", cacheManager.getCacheNames().size());
    }
}
