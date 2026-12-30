package org.example.todayup.hiking.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.hiking.entity.HikingCandidateEntity;
import org.example.todayup.hiking.entity.HikingParticipantEntity;
import org.example.todayup.hiking.entity.HikingPlanEntity;
import org.example.todayup.hiking.entity.HikingVoteEntity;
import org.example.todayup.hiking.exception.HikingExceptionCode;
import org.example.todayup.hiking.presentation.request.CandidateRequest;
import org.example.todayup.hiking.presentation.request.CreateHikingPlanRequest;
import org.example.todayup.hiking.presentation.response.HikingPlanResponse;
import org.example.todayup.hiking.presentation.response.JoinResponse;
import org.example.todayup.hiking.repository.HikingCandidateJpaRepository;
import org.example.todayup.hiking.repository.HikingParticipantJpaRepository;
import org.example.todayup.hiking.repository.HikingPlanJpaRepository;
import org.example.todayup.hiking.repository.HikingVoteJpaRepository;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.exception.MountainExceptionCode;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.user.entity.UserEntity;
import org.example.todayup.user.exception.UserExceptionCode;
import org.example.todayup.user.repository.UserJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 값을 바꾸는 메서드는 산행 행을 먼저 잠근 뒤 나머지를 읽는다. 순서를 바꾸면 안 된다.
 * MySQL은 트랜잭션에서 처음 읽은 시점의 값을 계속 보여 주므로, 잠그기 전에 읽으면 기다리는 동안 바뀐 값을 놓친다.
 */
@Service
@RequiredArgsConstructor
public class HikingPlanService {

    private static final int MIN_CANDIDATES = 2;
    private static final int MAX_CANDIDATES = 5;
    private static final int MAX_PARTICIPANTS = 30;
    private static final int MAX_TITLE_LENGTH = 30;
    private static final int MAX_NAME_LENGTH = 10;

    private final HikingPlanJpaRepository plans;
    private final HikingCandidateJpaRepository candidates;
    private final HikingParticipantJpaRepository participants;
    private final HikingVoteJpaRepository votes;
    private final CourseJpaRepository courses;
    private final UserJpaRepository users;

    @Transactional
    public HikingPlanResponse create(Long userId, CreateHikingPlanRequest request) {
        UserEntity host = users.findById(userId)
                .orElseThrow(() -> new TodayUpException(UserExceptionCode.USER_NOT_FOUND));
        String title = requireText(request.title(), MAX_TITLE_LENGTH, HikingExceptionCode.INVALID_TITLE);
        List<CandidateRequest> requested = request.candidates() == null ? List.of() : request.candidates();
        if (requested.size() < MIN_CANDIDATES || requested.size() > MAX_CANDIDATES) {
            throw new TodayUpException(HikingExceptionCode.INVALID_CANDIDATE_COUNT);
        }
        List<CandidateRequest> normalized = requested.stream().map(this::validate).toList();
        if (normalized.stream().distinct().count() != normalized.size()) {
            throw new TodayUpException(HikingExceptionCode.DUPLICATED_CANDIDATE);
        }

        HikingPlanEntity plan = plans.save(HikingPlanEntity.builder()
                .linkToken(RandomToken.create())
                .title(title)
                .host(host)
                .build());
        Map<Long, CourseEntity> coursesById = courses
                .findAllById(normalized.stream().map(CandidateRequest::courseId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(CourseEntity::getId, Function.identity()));
        candidates.saveAll(normalized.stream()
                .map(candidate -> toCandidate(plan, coursesById.get(candidate.courseId()), candidate.startAt()))
                .toList());
        return toResponses(List.of(plan), userId, null).getFirst();
    }

    @Transactional(readOnly = true)
    public List<HikingPlanResponse> getMine(Long userId) {
        return toResponses(plans.findAllByHost(userId), userId, null);
    }

    @Transactional(readOnly = true)
    public HikingPlanResponse get(String linkToken, Long userId, String participantToken) {
        HikingPlanEntity plan = plans.findWithHost(linkToken).orElseThrow(this::planNotFound);
        return toResponses(List.of(plan), userId, participantToken).getFirst();
    }

    @Transactional
    public JoinResponse join(String linkToken, String requestedName) {
        String name = requireText(requestedName, MAX_NAME_LENGTH, HikingExceptionCode.INVALID_NAME);
        HikingPlanEntity plan = lockForUpdate(linkToken);
        requireNotConfirmed(plan);
        if (candidates.findAllByPlanId(plan.getId()).stream().allMatch(this::isPast)) {
            throw new TodayUpException(HikingExceptionCode.PAST_CANDIDATE);
        }
        int joined = participants.countByPlanId(plan.getId());
        if (joined >= MAX_PARTICIPANTS) {
            throw new TodayUpException(HikingExceptionCode.PLAN_FULL);
        }
        if (participants.existsByPlanIdAndName(plan.getId(), name)) {
            throw new TodayUpException(HikingExceptionCode.DUPLICATED_NAME);
        }

        String token = RandomToken.create();
        HikingParticipantEntity participant = participants.save(HikingParticipantEntity.builder()
                .plan(plan)
                .name(name)
                .joinOrder(joined + 1)
                .tokenHash(RandomToken.hash(token))
                .build());
        return new JoinResponse(participant.getId(), token);
    }

    @Transactional
    public void vote(String linkToken, Long candidateId, String participantToken) {
        HikingPlanEntity plan = lockForVote(linkToken);
        HikingParticipantEntity participant = requireParticipant(plan, participantToken);
        HikingCandidateEntity candidate = requireUpcomingCandidate(plan, candidateId);
        votes.insertIfAbsent(candidate.getId(), participant.getId());
    }

    @Transactional
    public void cancelVote(String linkToken, Long candidateId, String participantToken) {
        HikingPlanEntity plan = lockForVote(linkToken);
        HikingParticipantEntity participant = requireParticipant(plan, participantToken);
        HikingCandidateEntity candidate = requireUpcomingCandidate(plan, candidateId);
        votes.deleteVote(candidate.getId(), participant.getId());
    }

    @Transactional
    public void addCandidate(String linkToken, Long userId, CandidateRequest request) {
        HikingPlanEntity plan = lockForUpdate(linkToken);
        requireHost(plan, userId);
        requireNotConfirmed(plan);
        CandidateRequest requested = validate(request);
        List<HikingCandidateEntity> existing = candidates.findAllByPlanId(plan.getId());
        if (existing.size() >= MAX_CANDIDATES) {
            throw new TodayUpException(HikingExceptionCode.INVALID_CANDIDATE_COUNT);
        }
        if (existing.stream().anyMatch(candidate -> candidate.getCourse().getId().equals(requested.courseId())
                && candidate.getStartAt().equals(requested.startAt()))) {
            throw new TodayUpException(HikingExceptionCode.DUPLICATED_CANDIDATE);
        }
        CourseEntity course = courses.findById(requested.courseId()).orElse(null);
        candidates.save(toCandidate(plan, course, requested.startAt()));
    }

    @Transactional
    public void confirm(String linkToken, Long userId, Long candidateId) {
        HikingPlanEntity plan = lockForUpdate(linkToken);
        requireHost(plan, userId);
        if (plan.isConfirmed() && plan.getConfirmedCandidate().getId().equals(candidateId)) {
            return;
        }
        requireNotConfirmed(plan);
        plan.confirm(requireUpcomingCandidate(plan, candidateId));
    }

    @Transactional
    public void cancelConfirmation(String linkToken, Long userId) {
        HikingPlanEntity plan = lockForUpdate(linkToken);
        requireHost(plan, userId);
        if (!plan.isConfirmed()) {
            return;
        }
        if (isPast(plan.getConfirmedCandidate())) {
            throw new TodayUpException(HikingExceptionCode.PAST_CANDIDATE);
        }
        plan.cancelConfirmation();
    }

    private HikingPlanEntity lockForUpdate(String linkToken) {
        return plans.findForUpdate(linkToken).orElseThrow(this::planNotFound);
    }

    private HikingPlanEntity lockForVote(String linkToken) {
        HikingPlanEntity plan = plans.findForVote(linkToken).orElseThrow(this::planNotFound);
        requireNotConfirmed(plan);
        return plan;
    }

    private TodayUpException planNotFound() {
        return new TodayUpException(HikingExceptionCode.PLAN_NOT_FOUND);
    }

    private void requireNotConfirmed(HikingPlanEntity plan) {
        if (plan.isConfirmed()) {
            throw new TodayUpException(HikingExceptionCode.ALREADY_CONFIRMED);
        }
    }

    private void requireHost(HikingPlanEntity plan, Long userId) {
        if (!plan.getHost().getId().equals(userId)) {
            throw new TodayUpException(HikingExceptionCode.NOT_HOST);
        }
    }

    private HikingParticipantEntity requireParticipant(HikingPlanEntity plan, String participantToken) {
        HikingParticipantEntity participant = findParticipant(plan, participantToken);
        if (participant == null) {
            throw new TodayUpException(HikingExceptionCode.NOT_PARTICIPANT);
        }
        return participant;
    }

    private HikingParticipantEntity findParticipant(HikingPlanEntity plan, String participantToken) {
        if (participantToken == null) {
            return null;
        }
        return participants.findByPlanIdAndTokenHash(plan.getId(), RandomToken.hash(participantToken)).orElse(null);
    }

    private HikingCandidateEntity requireUpcomingCandidate(HikingPlanEntity plan, Long candidateId) {
        HikingCandidateEntity candidate = candidates.findByIdAndPlanId(candidateId, plan.getId())
                .orElseThrow(() -> new TodayUpException(HikingExceptionCode.CANDIDATE_NOT_FOUND));
        if (isPast(candidate)) {
            throw new TodayUpException(HikingExceptionCode.PAST_CANDIDATE);
        }
        return candidate;
    }

    private boolean isPast(HikingCandidateEntity candidate) {
        return candidate.getStartAt().isBefore(LocalDateTime.now());
    }

    private CandidateRequest validate(CandidateRequest candidate) {
        LocalDateTime now = LocalDateTime.now();
        if (candidate == null || candidate.courseId() == null || candidate.startAt() == null
                || candidate.startAt().isBefore(now) || candidate.startAt().isAfter(now.plusYears(1))) {
            throw new TodayUpException(HikingExceptionCode.INVALID_CANDIDATE);
        }
        return new CandidateRequest(candidate.courseId(), candidate.startAt().truncatedTo(ChronoUnit.MINUTES));
    }

    private String requireText(String value, int maxLength, HikingExceptionCode code) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty() || text.length() > maxLength) {
            throw new TodayUpException(code);
        }
        return text;
    }

    private HikingCandidateEntity toCandidate(HikingPlanEntity plan, CourseEntity course, LocalDateTime startAt) {
        if (course == null) {
            throw new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND);
        }
        return HikingCandidateEntity.builder().plan(plan).course(course).startAt(startAt).build();
    }

    // 산행이 여러 개여도 후보, 참여자, 투표를 한 번씩만 조회한다.
    private List<HikingPlanResponse> toResponses(List<HikingPlanEntity> found, Long userId, String participantToken) {
        if (found.isEmpty()) {
            return List.of();
        }
        List<Long> planIds = found.stream().map(HikingPlanEntity::getId).toList();
        Map<Long, List<HikingCandidateEntity>> candidatesByPlan = candidates.findAllWithCourse(planIds).stream()
                .collect(Collectors.groupingBy(candidate -> candidate.getPlan().getId()));
        Map<Long, List<HikingParticipantEntity>> participantsByPlan = participants
                .findAllByPlanIdInOrderByJoinOrder(planIds).stream()
                .collect(Collectors.groupingBy(participant -> participant.getPlan().getId()));
        Map<Long, List<HikingVoteEntity>> votesByCandidate = votes.findAllByPlanIds(planIds).stream()
                .collect(Collectors.groupingBy(vote -> vote.getCandidate().getId()));
        String tokenHash = participantToken == null ? null : RandomToken.hash(participantToken);

        return found.stream()
                .map(plan -> toResponse(
                        plan,
                        Objects.equals(plan.getHost().getId(), userId),
                        tokenHash,
                        candidatesByPlan.getOrDefault(plan.getId(), List.of()),
                        participantsByPlan.getOrDefault(plan.getId(), List.of()),
                        votesByCandidate
                ))
                .toList();
    }

    private HikingPlanResponse toResponse(
            HikingPlanEntity plan,
            boolean host,
            String tokenHash,
            List<HikingCandidateEntity> planCandidates,
            List<HikingParticipantEntity> planParticipants,
            Map<Long, List<HikingVoteEntity>> votesByCandidate
    ) {
        Long myParticipantId = planParticipants.stream()
                .filter(participant -> participant.getTokenHash().equals(tokenHash))
                .map(HikingParticipantEntity::getId)
                .findFirst()
                .orElse(null);
        return new HikingPlanResponse(
                plan.getLinkToken(),
                plan.getTitle(),
                plan.getHost().getNickname(),
                host,
                myParticipantId,
                plan.isConfirmed() ? plan.getConfirmedCandidate().getId() : null,
                planParticipants.stream()
                        .map(participant -> new HikingPlanResponse.Participant(
                                participant.getId(), participant.getName(), participant.getJoinOrder()))
                        .toList(),
                planCandidates.stream()
                        .map(candidate -> toCandidateResponse(
                                candidate, votesByCandidate.getOrDefault(candidate.getId(), List.of())))
                        .toList()
        );
    }

    private HikingPlanResponse.Candidate toCandidateResponse(
            HikingCandidateEntity candidate,
            List<HikingVoteEntity> candidateVotes
    ) {
        CourseEntity course = candidate.getCourse();
        MountainEntity mountain = course.getMountainEntity();
        return new HikingPlanResponse.Candidate(
                candidate.getId(),
                mountain.getId(),
                mountain.getName(),
                mountain.getImageEntity() == null ? null : mountain.getImageEntity().getImageUrl(),
                course.getId(),
                course.getName(),
                candidate.getStartAt(),
                isPast(candidate),
                // 참여자 번호는 들어온 순서대로 커지므로 번호순이 곧 들어온 순서다.
                candidateVotes.stream().map(vote -> vote.getParticipant().getId()).sorted().toList()
        );
    }
}
