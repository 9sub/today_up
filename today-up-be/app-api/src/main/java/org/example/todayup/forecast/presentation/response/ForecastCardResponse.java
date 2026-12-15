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
        Double precipitationProbability,
        String probabilityDescription,
        PrecipitationType precipitationType,
        String precipitationTypeDescription,
        Sky sky,
        String skyDescription,
        double windSpeed,
        String windSpeedDescription,
        double humidity,
        String humidityDescription,
        Double highestTemperature,
        Double lowestTemperature,
        String windDirection,
        LocalTime sunrise,
        LocalTime sunset
) {
}
