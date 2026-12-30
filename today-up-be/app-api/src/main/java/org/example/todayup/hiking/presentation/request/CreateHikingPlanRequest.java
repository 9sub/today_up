package org.example.todayup.hiking.presentation.request;

import java.util.List;

public record CreateHikingPlanRequest(
        String title,
        List<CandidateRequest> candidates
) {
}
