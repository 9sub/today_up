package org.example.todayup.dev;

import java.time.LocalDate;

public record DevForecastSeedResponse(
        LocalDate startDate,
        LocalDate endDate,
        int gridCount,
        int mountainCount,
        int forecastCount,
        int dailyTemperatureCount,
        int sunTimeCount
) {
}
