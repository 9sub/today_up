package org.example.todayup.forecast.presentation.response;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.example.todayup.ai.presentation.response.PackingRecommendationResponse;

public record CourseForecastResponse(
        ForecastCardResponse startCard,
        ForecastCardResponse arrivalCard,
        ForecastCardResponse adjustedArrivalCard,
        ForecastCardResponse descentCard,
        int courseAltitude,
        String recommendComment,
        String adjustedRecommendComment,
        Long mountainId,
        String mountainName,
        Long courseId,
        String courseName,
        String courseImageUrl,
        String mountainImageUrl,
        LocalDateTime startDateTime,
        LocalDateTime arrivalDateTime,
        LocalDateTime descentDateTime,
        LocalTime sunrise,
        LocalTime sunset,
        boolean altitudeCorrectionApplied,
        List<ForecastResponse> hourlyForecasts,
        PackingRecommendationResponse aiPackingRecommendation
) {
}
