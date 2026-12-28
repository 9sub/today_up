package org.example.todayup.mountain.presentation.response;

import org.example.todayup.mountain.domain.Level;

public record CourseDetailResponse(
        Long id,
        Long mountainId,
        String mountainName,
        String mountainImageUrl,
        String name,
        Level level,
        double totalDistance,
        double totalDuration,
        int altitude,
        String imageUrl
) {
}
