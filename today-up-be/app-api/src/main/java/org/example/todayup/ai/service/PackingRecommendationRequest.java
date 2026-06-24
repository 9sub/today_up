package org.example.todayup.ai.service;

import java.time.LocalDateTime;

// corse id, mountain id, start date time, 시간을 10분단위로
// 코스단위로 시간은 10분단위로 해시를 만든다음에 ~~

public record PackingRecommendationRequest(
        Long courseId,
        String mountainName,
        String courseName,
        int courseAltitude,
        double totalDistance,
        double totalDuration,
        LocalDateTime startDateTime,
        boolean altitudeCorrectionApplied,
        PackingForecastSnapshot start,
        PackingForecastSnapshot arrival,
        PackingForecastSnapshot descent
) {
}
