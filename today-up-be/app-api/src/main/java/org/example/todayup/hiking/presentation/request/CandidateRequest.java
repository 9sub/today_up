package org.example.todayup.hiking.presentation.request;

import java.time.LocalDateTime;

public record CandidateRequest(
        Long courseId,
        LocalDateTime startAt
) {
}
