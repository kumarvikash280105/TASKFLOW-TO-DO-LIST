package com.taskflow.config;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

@Component
public class WorkspaceCacheEvictor {

    private final CacheManager cacheManager;

    public WorkspaceCacheEvictor(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictUserAnalyticsAndDashboard(Long userId) {
        if (userId == null) return;
        evict(CacheConfig.CACHE_DASHBOARD, userId);
        evict(CacheConfig.CACHE_ANALYTICS, userId);
        evict(CacheConfig.CACHE_SCORE, userId);
    }

    public void evictUserAll(Long userId) {
        if (userId == null) return;
        evictUserAnalyticsAndDashboard(userId);
        evict(CacheConfig.CACHE_CATEGORIES, userId);
    }

    private void evict(String cacheName, Long key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.evict(key);
        }
    }
}
