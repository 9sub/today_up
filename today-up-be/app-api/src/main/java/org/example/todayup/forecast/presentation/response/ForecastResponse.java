package org.example.todayup.forecast.presentation.response;

import java.time.LocalDateTime;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;

public record ForecastResponse(
        LocalDateTime dateTime,
        double temperature,
        String precipitation,
        double precipitationProbability,
        PrecipitationType precipitationType,
        Sky sky,
        double humidity,
        double windSpeed
) {
}
