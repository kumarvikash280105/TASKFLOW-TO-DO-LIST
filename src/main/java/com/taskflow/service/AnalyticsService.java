package com.taskflow.service;

import com.taskflow.dto.analytics.AnalyticsOverviewResponse;
import com.taskflow.dto.analytics.AnalyticsSeriesPoint;
import com.taskflow.dto.analytics.CategoryBreakdownItem;
import java.util.List;

public interface AnalyticsService {

    AnalyticsOverviewResponse getOverview(Long userId);

    List<AnalyticsSeriesPoint> getWeeklySeries(Long userId);

    List<AnalyticsSeriesPoint> getMonthlySeries(Long userId);

    List<CategoryBreakdownItem> getCategoryDistribution(Long userId);
}
