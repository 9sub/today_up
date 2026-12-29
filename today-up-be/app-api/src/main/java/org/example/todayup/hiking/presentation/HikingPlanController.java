package org.example.todayup.hiking.presentation;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.auth.jwt.JwtResolver;
import org.example.todayup.hiking.presentation.request.CandidateRequest;
import org.example.todayup.hiking.presentation.request.ConfirmRequest;
import org.example.todayup.hiking.presentation.request.CreateHikingPlanRequest;
import org.example.todayup.hiking.presentation.request.JoinRequest;
import org.example.todayup.hiking.presentation.response.HikingPlanResponse;
import org.example.todayup.hiking.presentation.response.JoinResponse;
import org.example.todayup.hiking.service.HikingPlanService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 만든 사람은 로그인 토큰(Authorization)으로, 친구는 이름을 적을 때 받은 값(X-Participant-Token)으로 확인한다. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class HikingPlanController {

    private static final String PARTICIPANT_TOKEN = "X-Participant-Token";

    private final HikingPlanService hikingPlanService;
    private final JwtResolver jwtResolver;

    @PostMapping("/hiking-plans")
    public ResponseEntity<HikingPlanResponse> create(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody CreateHikingPlanRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(hikingPlanService.create(jwtResolver.getUserId(authorization), request));
    }

    @GetMapping("/users/me/hiking-plans")
    public ResponseEntity<List<HikingPlanResponse>> getMine(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        return ResponseEntity.ok(hikingPlanService.getMine(jwtResolver.getUserId(authorization)));
    }

    @GetMapping("/hiking-plans/{linkToken}")
    public ResponseEntity<HikingPlanResponse> get(
            @PathVariable String linkToken,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = PARTICIPANT_TOKEN, required = false) String participantToken
    ) {
        // 친구도 보는 화면이라 로그인이 만료됐다고 막지 않고, 만든 사람이 아닌 것으로만 다룬다.
        Long userId = jwtResolver.validate(authorization) ? jwtResolver.getUserId(authorization) : null;
        return ResponseEntity.ok(hikingPlanService.get(linkToken, userId, participantToken));
    }

    @PostMapping("/hiking-plans/{linkToken}/participants")
    public ResponseEntity<JoinResponse> join(@PathVariable String linkToken, @RequestBody JoinRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(hikingPlanService.join(linkToken, request.name()));
    }

    @PutMapping("/hiking-plans/{linkToken}/candidates/{candidateId}/vote")
    public ResponseEntity<Void> vote(
            @PathVariable String linkToken,
            @PathVariable Long candidateId,
            @RequestHeader(value = PARTICIPANT_TOKEN, required = false) String participantToken
    ) {
        hikingPlanService.vote(linkToken, candidateId, participantToken);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/hiking-plans/{linkToken}/candidates/{candidateId}/vote")
    public ResponseEntity<Void> cancelVote(
            @PathVariable String linkToken,
            @PathVariable Long candidateId,
            @RequestHeader(value = PARTICIPANT_TOKEN, required = false) String participantToken
    ) {
        hikingPlanService.cancelVote(linkToken, candidateId, participantToken);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/hiking-plans/{linkToken}/candidates")
    public ResponseEntity<Void> addCandidate(
            @PathVariable String linkToken,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody CandidateRequest request
    ) {
        hikingPlanService.addCandidate(linkToken, jwtResolver.getUserId(authorization), request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PutMapping("/hiking-plans/{linkToken}/confirmation")
    public ResponseEntity<Void> confirm(
            @PathVariable String linkToken,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody ConfirmRequest request
    ) {
        hikingPlanService.confirm(linkToken, jwtResolver.getUserId(authorization), request.candidateId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/hiking-plans/{linkToken}/confirmation")
    public ResponseEntity<Void> cancelConfirmation(
            @PathVariable String linkToken,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        hikingPlanService.cancelConfirmation(linkToken, jwtResolver.getUserId(authorization));
        return ResponseEntity.noContent().build();
    }
}
