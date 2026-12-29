package org.example.todayup.hiking.presentation.response;

/** participantToken은 이때 한 번만 준다. 브라우저가 보관했다가 후보를 고를 때 보낸다. */
public record JoinResponse(
        Long participantId,
        String participantToken
) {
}
