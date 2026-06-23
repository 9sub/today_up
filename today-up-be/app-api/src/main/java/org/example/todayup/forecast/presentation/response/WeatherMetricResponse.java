package org.example.todayup.forecast.presentation.response;

import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;

public record WeatherMetricResponse(
        PrecipitationType precipitationType,
        Sky sky,
        double surfaceTemperature,
        double topTemperature,
        double surfaceWindSpeed,
        double topWindSpeed
) {
}
