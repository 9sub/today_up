package org.example.todayup.hiking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.hiking.exception.HikingExceptionCode;
import org.example.todayup.hiking.presentation.request.CandidateRequest;
import org.example.todayup.hiking.presentation.request.CreateHikingPlanRequest;
import org.example.todayup.hiking.presentation.response.HikingPlanResponse;
import org.example.todayup.hiking.presentation.response.JoinResponse;
import org.example.todayup.hiking.service.HikingPlanService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(HikingTestData.class)
class HikingPlanConcurrencyTest {

    @Autowired
    private HikingPlanService service;
    @Autowired
    private HikingTestData data;
    @Autowired
    private TransactionTemplate transaction;

    private Long hostId;
    private Long courseId;
    private String link;
    private Long candidateId;

    @BeforeEach
    void setUp() {
        hostId = data.saveUser("민수");
        courseId = data.saveCourse();
        HikingPlanResponse plan = service.create(hostId,
                new CreateHikingPlanRequest("1월 산행", HikingTestData.candidates(courseId, 2)));
        link = plan.linkToken();
        candidateId = plan.candidates().getFirst().id();
    }

    @AfterEach
    void tearDown() {
        data.delete(hostId, courseId);
    }

    @Test
    void countsOneVoteWhenOnePersonClicksManyTimesAtOnce() throws Exception {
        String token = service.join(link, "지영").participantToken();

        List<Object> results = runAtOnce(IntStream.range(0, 50).<Callable<Object>>mapToObj(i -> () -> {
            service.vote(link, candidateId, token);
            return "ok";
        }).toList());

        assertThat(results).containsOnly("ok");
        assertThat(votes()).hasSize(1);
    }

    @Test
    void givesDifferentOrderToPeopleJoiningAtOnce() throws Exception {
        List<Object> results = runAtOnce(IntStream.range(0, 10)
                .<Callable<Object>>mapToObj(i -> () -> service.join(link, "친구" + i)).toList());

        assertThat(results).hasOnlyElementsOfType(JoinResponse.class);
        assertThat(service.get(link, null, null).participants())
                .extracting(HikingPlanResponse.Participant::joinOrder)
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
    }

    @Test
    void makesOnePersonWhenTheSameNameIsSentAtOnce() throws Exception {
        List<Object> results = runAtOnce(IntStream.range(0, 10)
                .<Callable<Object>>mapToObj(i -> () -> service.join(link, "지영")).toList());

        assertThat(results).filteredOn(JoinResponse.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(HikingExceptionCode.DUPLICATED_NAME::equals).hasSize(9);
    }

    @Test
    void keepsFiveCandidatesWhenManyAreAddedAtOnce() throws Exception {
        List<Object> results = runAtOnce(IntStream.range(0, 10).<Callable<Object>>mapToObj(i -> () -> {
            service.addCandidate(link, hostId,
                    new CandidateRequest(courseId, HikingTestData.START.plusDays(20 + i)));
            return "ok";
        }).toList());

        assertThat(results).filteredOn("ok"::equals).hasSize(3);
        assertThat(service.get(link, null, null).candidates()).hasSize(5);
    }

    @Test
    void voteWaitsForConfirmationAndIsRejected() throws Exception {
        String token = service.join(link, "지영").participantToken();

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<?> vote = transaction.execute(status -> {
                service.confirm(link, hostId, candidateId);
                // 확정이 아직 저장되기 전에 투표가 들어온다.
                Future<?> started = executor.submit(() -> service.vote(link, candidateId, token));
                assertWaiting(started);
                return started;
            });

            assertThatThrownBy(() -> vote.get(10, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .cause()
                    .isInstanceOfSatisfying(TodayUpException.class, exception ->
                            assertThat(exception.exceptionCode()).isEqualTo(HikingExceptionCode.ALREADY_CONFIRMED));
        }
        assertThat(votes()).isEmpty();
    }

    @Test
    void confirmationWaitsForVoteInProgress() throws Exception {
        String token = service.join(link, "지영").participantToken();

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<?> confirm = transaction.execute(status -> {
                service.vote(link, candidateId, token);
                Future<?> started = executor.submit(() -> service.confirm(link, hostId, candidateId));
                assertWaiting(started);
                return started;
            });
            confirm.get(10, TimeUnit.SECONDS);
        }
        assertThat(service.get(link, null, null).confirmedCandidateId()).isEqualTo(candidateId);
        assertThat(votes()).hasSize(1);
    }

    @Test
    void votesDoNotWaitForEachOther() throws Exception {
        String first = service.join(link, "지영").participantToken();
        String second = service.join(link, "현우").participantToken();

        transaction.executeWithoutResult(status -> {
            service.vote(link, candidateId, first);
            CompletableFuture.runAsync(() -> service.vote(link, candidateId, second))
                    .orTimeout(5, TimeUnit.SECONDS)
                    .join();
        });

        assertThat(votes()).hasSize(2);
    }

    private List<Long> votes() {
        return service.get(link, null, null).candidates().getFirst().participantIds();
    }

    private void assertWaiting(Future<?> future) {
        assertThatThrownBy(() -> future.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
    }

    // 모두 준비된 뒤 한꺼번에 시작한다. 거절된 요청은 오류 코드로 돌려준다.
    private List<Object> runAtOnce(List<Callable<Object>> tasks) throws Exception {
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Object> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<Object>> futures = tasks.stream().map(task -> executor.submit(() -> {
                ready.countDown();
                go.await();
                try {
                    return task.call();
                } catch (TodayUpException exception) {
                    return exception.exceptionCode();
                }
            })).toList();
            ready.await();
            go.countDown();
            for (Future<Object> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
        }
        return results;
    }
}
