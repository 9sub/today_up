package org.example.todayup.forecast.presentation.response;

import java.time.LocalDateTime;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;

public record WeatherMetricResponse(
        LocalDateTime dateTime,
        PrecipitationType precipitationType,
        String precipitationTypeDescription,
        Sky sky,
        double temperature,
        double windSpeed,
        String precipitation,
        Double precipitationProbability,
        double humidity
) {
}
