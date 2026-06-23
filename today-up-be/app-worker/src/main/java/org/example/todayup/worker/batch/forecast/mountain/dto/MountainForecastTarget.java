package org.example.todayup.worker.batch.forecast.mountain.dto;

public record MountainForecastTarget(
        long mountainId,
        int mountainCode,
        int gridId
) {
}
