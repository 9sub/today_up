package org.example.todayup.forecast.presentation.response;

public record MountainCardResponse(
        Long mountainId,
        String mountainName,
        String mountainImageUrl,
        String mountainDescription,
        WeatherMetricResponse weatherMetric
) {
}
