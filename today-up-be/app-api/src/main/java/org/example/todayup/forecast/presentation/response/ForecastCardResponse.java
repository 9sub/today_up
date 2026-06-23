package org.example.todayup.forecast.presentation.response;

import java.time.LocalDateTime;
import java.time.LocalTime;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;

public record ForecastCardResponse(
        String title,
        LocalDateTime dateTime,
        String hikingActivity,
        double temperature,
        double apparentTemperature,
        String temperatureDescription,
        String precipitation,
        String probabilityDescription,
        PrecipitationType precipitationType,
        Sky sky,
        String skyDescription,
        double windSpeed,
        String windSpeedDescription,
        double humidity,
        String humidityDescription,
        double highestTemperature,
        double lowestTemperature,
        String windDirection,
        LocalTime sunrise,
        LocalTime sunset,
        Double theoreticalTemperature,
        Double theoreticalWindSpeed
) {
}
