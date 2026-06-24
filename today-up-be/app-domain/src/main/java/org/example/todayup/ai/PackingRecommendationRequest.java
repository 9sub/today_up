package org.example.todayup.ai;

import java.time.LocalDateTime;

public record PackingRecommendationRequest(
        Long courseId,
        String mountainName,
        String courseName,
        int courseAltitude,
        double totalDistance,
        double totalDuration,
        LocalDateTime startDateTime,
        boolean altitudeCorrectionApplied,
        PackingForecastSnapshot start,
        PackingForecastSnapshot arrival,
        PackingForecastSnapshot descent
) {
}
