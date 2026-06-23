package org.example.todayup.worker.batch.forecast.midterm.dto;

import java.time.LocalDate;

public record MidtermForecastRow(
        String landRegId,
        String temperatureRegId,
        String regionName,
        String tmFc,
        LocalDate forecastDate,
        String period,
        String forecastText,
        Integer precipitationProbability,
        Double minTemperature,
        Double maxTemperature
) {
}
