package org.example.todayup.forecast.presentation.response;

import java.time.LocalTime;

public record CourseCardSummaryResponse(
        Long mountainId,
        String mountainName,
        String mountainImageUrl,
        Long courseId,
        String courseName,
        String courseImageUrl,
        double distance,
        double duration,
        LocalTime sunrise,
        LocalTime sunset
) {
}
