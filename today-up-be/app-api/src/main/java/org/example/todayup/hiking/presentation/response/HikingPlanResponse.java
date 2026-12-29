package org.example.todayup.hiking.presentation.response;

import java.time.LocalDateTime;
import java.util.List;

public record HikingPlanResponse(
        String linkToken,
        String title,
        String hostName,
        boolean host,
        Long myParticipantId,
        Long confirmedCandidateId,
        List<Participant> participants,
        List<Candidate> candidates
) {

    public record Participant(
            Long id,
            String name,
            int joinOrder
    ) {
    }

    public record Candidate(
            Long id,
            Long mountainId,
            String mountainName,
            String mountainImageUrl,
            Long courseId,
            String courseName,
            LocalDateTime startAt,
            boolean past,
            List<Long> participantIds
    ) {
    }
}
