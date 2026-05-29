package org.example.todayup.mountain.presentation.response;

public record MountainSummaryResponse(
        Long id,
        int code,
        String name,
        int altitude,
        String description,
        String imageUrl
) {
}
