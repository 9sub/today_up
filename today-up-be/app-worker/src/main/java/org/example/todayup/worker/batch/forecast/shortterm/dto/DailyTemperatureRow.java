package org.example.todayup.worker.batch.forecast.shortterm.dto;

import java.time.LocalDate;

public record DailyTemperatureRow(
        int gridId,
        LocalDate date,
        Double highestTemperature,
        Double lowestTemperature
) {
}
