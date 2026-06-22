package org.example.todayup.worker.batch.forecast.mountain.dto;

import java.time.LocalDateTime;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;

public record MountainForecastRow(
        int gridId,
        LocalDateTime dateTime,
        double temperature,
        String precipitation,
        Sky sky,
        double humidity,
        PrecipitationType precipitationType,
        WindDirection windDir,
        double windSpeed,
        double precipitationProbability,
        String snowAccumulation
) {
}
