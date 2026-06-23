package org.example.todayup.worker.batch.forecast.midterm.dto;

public record MidtermForecastTarget(
        String landRegId,
        String temperatureRegId,
        String regionName
) {
}
