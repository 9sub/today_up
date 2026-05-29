package org.example.todayup.mountain.presentation.response;

public record CoursePointResponse(
        Long id,
        double latitude,
        double longitude,
        Integer gridId,
        Integer gridX,
        Integer gridY
) {
}
