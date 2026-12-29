package org.example.todayup.worker.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.example.todayup.worker.ai.client.ClaudePackingRecommendationClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class PackingRecommendationStreamConsumerTest {

    private static final String STREAM = "test-trigger";
    private static final String GROUP = "test-workers";
    private static final Duration LONG_IDLE = Duration.ofMinutes(2);
    private static final PackingRecommendationResponse AI_ANSWER = new PackingRecommendationResponse(
            "추천", List.of("아이젠"), List.of(), List.of(), "AI");
    private static final String AI_ANSWER_JSON =
            "{\"summary\":\"추천\",\"essentials\":[\"아이젠\"],\"optionalItems\":[],\"cautionItems\":[],\"source\":\"AI\"}";

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redis;

    private final ClaudePackingRecommendationClient ai = mock(ClaudePackingRecommendationClient.class);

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
    void clearRedis() {
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
    }

    @Test
    void callsAiInParallelButNeverMoreThanTheLimit() throws Exception {
        CountDownLatch aiAnswers = new CountDownLatch(1);
        AtomicInteger calling = new AtomicInteger();
        AtomicInteger mostCalling = new AtomicInteger();
        when(ai.generate(any())).thenAnswer(invocation -> {
            mostCalling.accumulateAndGet(calling.incrementAndGet(), Math::max);
            aiAnswers.await();
            calling.decrementAndGet();
            return Optional.of(AI_ANSWER);
        });
        PackingRecommendationStreamConsumer consumer = consumer(3, LONG_IDLE);
        for (int courseId = 1; courseId <= 7; courseId++) {
            request(courseId);
        }

        Thread poller = Thread.startVirtualThread(() -> pollUntilInterrupted(consumer));
        try {
            await().atMost(Duration.ofSeconds(10)).until(() -> calling.get() == 3);
            Thread.sleep(300);
            // 빈자리가 없으면 나머지 4건은 꺼내지도 않는다.
            assertThat(calling.get()).isEqualTo(3);
            assertThat(unfinishedCount()).isEqualTo(3);

            aiAnswers.countDown();
            await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);
        } finally {
            poller.interrupt();
        }

        assertThat(mostCalling.get()).isEqualTo(3);
        for (int courseId = 1; courseId <= 7; courseId++) {
            assertThat(redis.opsForValue().get("result:" + courseId)).contains("아이젠");
        }
    }

    @Test
    void keepsAiAnswersLongButFailuresOnlyBriefly() throws Exception {
        PackingRecommendationStreamConsumer consumer = consumer(5, LONG_IDLE);
        when(ai.generate(any()))
                .thenReturn(Optional.of(AI_ANSWER))
                .thenThrow(new IllegalStateException("AI가 거절함"));

        request(1);
        consumer.poll();
        await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);
        request(2);
        consumer.poll();
        await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);

        assertThat(redis.opsForValue().get("result:1")).contains("\"source\":\"AI\"");
        assertThat(redis.getExpire("result:1")).isGreaterThan(3 * 60 * 60);
        assertThat(redis.opsForValue().get("result:2")).contains("AI_ERROR");
        assertThat(redis.getExpire("result:2")).isBetween(1L, 60L);
        assertThat(unfinishedCount()).isZero();
    }

    @Test
    void processesRequestLeftByAStoppedWorker() throws Exception {
        when(ai.generate(any())).thenReturn(Optional.of(AI_ANSWER));
        PackingRecommendationStreamConsumer consumer = consumer(5, Duration.ofMillis(100));
        request(1);
        takeAndStop();
        Thread.sleep(200);

        consumer.poll();

        await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);
        assertThat(redis.opsForValue().get("result:1")).contains("아이젠");
        assertThat(unfinishedCount()).isZero();
    }

    @Test
    void leavesRequestThatAnotherWorkerIsStillProcessing() throws Exception {
        PackingRecommendationStreamConsumer consumer = consumer(5, LONG_IDLE);
        request(1);
        takeAndStop();

        consumer.poll();

        assertThat(unfinishedCount()).isEqualTo(1);
        verify(ai, never()).generate(any());
    }

    @Test
    void givesUpRequestThatNeverFinishes() throws Exception {
        PackingRecommendationStreamConsumer consumer = consumer(5, Duration.ofMillis(100));
        RecordId recordId = request(1);
        takeAndStop();
        redis.opsForStream().claim(STREAM, GROUP, "stopped-worker", Duration.ZERO, recordId);
        redis.opsForStream().claim(STREAM, GROUP, "stopped-worker", Duration.ZERO, recordId);
        Thread.sleep(200);

        consumer.poll();

        assertThat(remainingCount()).isZero();
        assertThat(unfinishedCount()).isZero();
        verify(ai, never()).generate(any());
    }

    @Test
    void doesNotCallAiWhenTheAnswerIsAlreadySaved() throws Exception {
        PackingRecommendationStreamConsumer consumer = consumer(5, LONG_IDLE);
        redis.opsForValue().set("result:1", AI_ANSWER_JSON, Duration.ofHours(4));
        request(1);

        consumer.poll();

        await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);
        verify(ai, never()).generate(any());
        assertThat(redis.opsForValue().get("result:1")).isEqualTo(AI_ANSWER_JSON);
        assertThat(redis.getExpire("result:1")).isGreaterThan(3 * 60 * 60);
    }

    @Test
    void callsAiAgainWhenOnlyAFailureIsSaved() throws Exception {
        when(ai.generate(any())).thenReturn(Optional.of(AI_ANSWER));
        PackingRecommendationStreamConsumer consumer = consumer(5, LONG_IDLE);
        redis.opsForValue().set("result:1", AI_ANSWER_JSON.replace("\"AI\"", "\"AI_ERROR\""), Duration.ofMinutes(1));
        request(1);

        consumer.poll();

        await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);
        assertThat(redis.opsForValue().get("result:1")).contains("\"source\":\"AI\"");
    }

    @Test
    void keepsThePendingMarkAliveWhileCallingAi() throws Exception {
        // 오래 밀려 표시가 이미 사라졌어도, 만드는 동안에는 다시 있어야 다른 사람이 또 요청하지 않는다.
        AtomicReference<String> mark = new AtomicReference<>();
        AtomicLong markSeconds = new AtomicLong();
        when(ai.generate(any())).thenAnswer(invocation -> {
            mark.set(redis.opsForValue().get("result:1"));
            markSeconds.set(redis.getExpire("result:1"));
            return Optional.of(AI_ANSWER);
        });
        PackingRecommendationStreamConsumer consumer = consumer(5, LONG_IDLE);
        request(1);

        consumer.poll();

        await().atMost(Duration.ofSeconds(10)).until(() -> remainingCount() == 0);
        assertThat(mark.get()).contains("PENDING");
        assertThat(markSeconds.get()).isBetween(100L, 120L);
    }

    private PackingRecommendationStreamConsumer consumer(int concurrency, Duration reclaimIdle) {
        PackingRecommendationStreamConsumer consumer = new PackingRecommendationStreamConsumer(
                redis, ai, Duration.ofHours(4), Duration.ofMinutes(1), STREAM, GROUP, "worker",
                100, concurrency, reclaimIdle, new SimpleMeterRegistry());
        consumer.ensureConsumerGroup();
        return consumer;
    }

    private void pollUntilInterrupted(PackingRecommendationStreamConsumer consumer) {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                consumer.poll();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private RecordId request(int courseId) {
        return redis.opsForStream().add(MapRecord.create(STREAM, Map.of(
                "cacheKey", "result:" + courseId,
                "request", "{\"courseId\":%d}".formatted(courseId))));
    }

    /** 요청을 꺼낸 뒤 완료하지 못하고 꺼진 서버를 흉내 낸다. */
    private void takeAndStop() {
        redis.opsForStream().read(
                Consumer.from(GROUP, "stopped-worker"),
                StreamReadOptions.empty().count(1),
                StreamOffset.create(STREAM, ReadOffset.lastConsumed()));
    }

    private long remainingCount() {
        return redis.opsForStream().size(STREAM);
    }

    private long unfinishedCount() {
        return redis.opsForStream().pending(STREAM, GROUP).getTotalPendingMessages();
    }
}
