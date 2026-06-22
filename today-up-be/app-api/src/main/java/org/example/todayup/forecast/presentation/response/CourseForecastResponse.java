package org.example.todayup.forecast.presentation.response;

public record CourseForecastResponse(
        ForecastCardResponse startCard,
        ForecastCardResponse arrivalCard,
        ForecastCardResponse adjustedArrivalCard,
        ForecastCardResponse descentCard,
        int courseAltitude,
        String recommendComment,
        String adjustedRecommendComment
) {
}
