package org.example.todayup.mountain.presentation.response;

import java.util.List;

public record MountainDetailResponse(
        Long id,
        int code,
        String name,
        int altitude,
        String description,
        String imageUrl,
        Integer gridId,
        Integer gridX,
        Integer gridY,
        List<CourseSummaryResponse> courses
) {
}
