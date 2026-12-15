package org.example.todayup.worker.batch.forecast.mountain.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record SunTimeRow(
        long mountainId,
        LocalDate date,
        LocalTime sunrise,
        LocalTime sunset
) {

    public SunTimeRow withoutSunset() {
        return new SunTimeRow(mountainId, date, sunrise, null);
    }
}
