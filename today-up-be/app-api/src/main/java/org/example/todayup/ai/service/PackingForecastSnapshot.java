package org.example.todayup.ai.service;

import java.time.LocalDateTime;

public record PackingForecastSnapshot(
        String title,
        LocalDateTime dateTime,
        String hikingActivity,
        double temperature,
        double apparentTemperature,
        String precipitation,
        String precipitationType,
        String skyDescription,
        double windSpeed,
        double humidity
) {
}
