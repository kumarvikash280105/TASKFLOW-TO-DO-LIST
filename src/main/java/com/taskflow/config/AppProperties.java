package com.taskflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "taskflow")
public class AppProperties {

    private String baseUrl = "http://localhost:8080";
    private Storage storage = new Storage();
    private Mail mail = new Mail();
    private Scheduler scheduler = new Scheduler();

    public static class Storage {
        private String uploadDir = "./uploads";
        private long maxFileSizeBytes = 10485760L;

        public String getUploadDir() {
            return uploadDir;
        }

        public void setUploadDir(String uploadDir) {
            this.uploadDir = uploadDir;
        }

        public long getMaxFileSizeBytes() {
            return maxFileSizeBytes;
        }

        public void setMaxFileSizeBytes(long maxFileSizeBytes) {
            this.maxFileSizeBytes = maxFileSizeBytes;
        }
    }

    public static class Mail {
        private boolean enabled = false;
        private String from = "noreply@taskflow.app";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }
    }

    public static class Scheduler {
        private long reminderFixedDelayMs = 60000L;

        public long getReminderFixedDelayMs() {
            return reminderFixedDelayMs;
        }

        public void setReminderFixedDelayMs(long reminderFixedDelayMs) {
            this.reminderFixedDelayMs = reminderFixedDelayMs;
        }
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public Mail getMail() {
        return mail;
    }

    public void setMail(Mail mail) {
        this.mail = mail;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public void setScheduler(Scheduler scheduler) {
        this.scheduler = scheduler;
    }
}
