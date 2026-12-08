package com.taskflow.dto.recommendation;

public record RecommendationInsight(
    String type,
    String severity,
    String title,
    String message
) {}
