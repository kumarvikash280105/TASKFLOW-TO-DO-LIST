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
    private RateLimit rateLimit = new RateLimit();
    private Ai ai = new Ai();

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

    public static class RateLimit {
        private boolean enabled = true;
        private int apiRequestsPerMinute = 180;
        private int authRequestsPerMinute = 25;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getApiRequestsPerMinute() {
            return apiRequestsPerMinute;
        }

        public void setApiRequestsPerMinute(int apiRequestsPerMinute) {
            this.apiRequestsPerMinute = apiRequestsPerMinute;
        }

        public int getAuthRequestsPerMinute() {
            return authRequestsPerMinute;
        }

        public void setAuthRequestsPerMinute(int authRequestsPerMinute) {
            this.authRequestsPerMinute = authRequestsPerMinute;
        }
    }

    public static class Ai {
        private String geminiApiKey = "";
        private String geminiModel = "gemini-1.5-flash";

        public String getGeminiApiKey() {
            return geminiApiKey;
        }

        public void setGeminiApiKey(String geminiApiKey) {
            this.geminiApiKey = geminiApiKey;
        }

        public String getGeminiModel() {
            return geminiModel;
        }

        public void setGeminiModel(String geminiModel) {
            this.geminiModel = geminiModel;
        }
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }

    public Ai getAi() {
        return ai;
    }

    public void setAi(Ai ai) {
        this.ai = ai;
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
