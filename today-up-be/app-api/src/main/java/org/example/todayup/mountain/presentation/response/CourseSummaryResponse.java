package org.example.todayup.mountain.presentation.response;

import org.example.todayup.mountain.domain.Level;

public record CourseSummaryResponse(
        Long id,
        String name,
        Level level,
        double totalDistance,
        double totalDuration,
        int altitude,
        String imageUrl
) {
}
