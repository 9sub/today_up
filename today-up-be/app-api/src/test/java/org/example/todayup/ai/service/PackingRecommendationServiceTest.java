package org.example.todayup.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.example.todayup.ai.PackingRecommendationCacheKeys;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class PackingRecommendationServiceTest {

    private static final String STREAM = "test-trigger";
    private static final String AI_ANSWER = """
            {"summary":"추천","essentials":["아이젠"],"source":"AI"}
            """;

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redis;

    private PackingRecommendationService service;

    @BeforeAll
    static void connect() {
        connectionFactory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redis = new StringRedisTemplate(connectionFactory);
    }

    @AfterAll
    static void disconnect() {
        connectionFactory.destroy();
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        service = new PackingRecommendationService(
                provider, true, Duration.ofHours(4), STREAM, new SimpleMeterRegistry());
    }

    @Test
    void requestsAiForEveryoneEvenWhenMorePeopleWaitThanCpuCores() {
        // AI가 답하지 않아 앞사람이 계속 기다려도, 뒷사람의 요청이 밀리지 않아야 한다.
        int people = Runtime.getRuntime().availableProcessors() * 2 + 10;

        for (long courseId = 1; courseId <= people; courseId++) {
            service.stream(requestOf(courseId));
        }

        try {
            await().atMost(Duration.ofSeconds(5)).until(() -> requestedCount() == people);
        } finally {
            for (long courseId = 1; courseId <= people; courseId++) {
                redis.opsForValue().set(cacheKeyOf(courseId), AI_ANSWER);
            }
        }
    }

    @Test
    void requestsAiOnlyOnceWhenManyPeopleAskForTheSameCourseAtTheSameTime() throws Exception {
        int people = 50;
        List<PackingRecommendationResponse> responses = new ArrayList<>();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(people)) {
            List<Future<PackingRecommendationResponse>> futures = new ArrayList<>();
            for (int person = 0; person < people; person++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return service.recommend(requestOf(1));
                }));
            }
            start.countDown();
            for (Future<PackingRecommendationResponse> future : futures) {
                responses.add(future.get());
            }
        }

        assertThat(requestedCount()).isEqualTo(1);
        assertThat(responses).extracting(PackingRecommendationResponse::source).containsOnly("PENDING");
        assertThat(redis.getExpire(cacheKeyOf(1))).isBetween(100L, 120L);
    }

    @Test
    void doesNotLeavePendingMarkWhenTheRequestCannotBeRegistered() {
        // 스트림 자리에 다른 종류의 값이 있으면 등록이 실패한다.
        redis.opsForValue().set(STREAM, "스트림이 아님");

        PackingRecommendationResponse response = service.recommend(requestOf(1));

        assertThat(response.source()).isEqualTo("AI_ERROR");
        assertThat(redis.hasKey(cacheKeyOf(1))).isFalse();
    }

    @Test
    void requestsAgainWhenTheSavedAnswerHasFieldsNoLongerUsed() {
        // 배포하기 전에 저장된 긴 답은 쓰지 않고 새로 만든다.
        redis.opsForValue().set(cacheKeyOf(1), """
                {"summary":"긴 추천","essentials":["아이젠"],"optionalItems":[],"cautionItems":[],"source":"AI"}
                """);

        assertThat(service.recommend(requestOf(1)).source()).isEqualTo("PENDING");
        assertThat(requestedCount()).isEqualTo(1);
    }

    @Test
    void requestsAgainWhenTheSavedAnswerCannotBeRead() {
        redis.opsForValue().set(cacheKeyOf(1), "읽을 수 없는 값", Duration.ofHours(4));

        service.recommend(requestOf(1));

        assertThat(requestedCount()).isEqualTo(1);
        assertThat(redis.opsForValue().get(cacheKeyOf(1))).contains("PENDING");
    }

    private long requestedCount() {
        return redis.opsForStream().size(STREAM);
    }

    private String cacheKeyOf(long courseId) {
        return PackingRecommendationCacheKeys.create(requestOf(courseId));
    }

    private PackingRecommendationRequest requestOf(long courseId) {
        return new PackingRecommendationRequest(
                courseId, "테스트산", "테스트 코스", 1000, 3.0, 2.0,
                LocalDateTime.of(2026, 12, 29, 9, 0), null, null, null);
    }
}
