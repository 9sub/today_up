package org.example.todayup.ai.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.LocalDateTime;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@SuppressWarnings("unchecked")
class PackingRecommendationServiceTest {

    private static final String AI_ANSWER = """
            {"summary":"추천","essentials":[],"optionalItems":[],"cautionItems":[],"source":"AI"}
            """;

    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final StreamOperations<String, Object, Object> streams = mock(StreamOperations.class);
    private PackingRecommendationService service;

    @BeforeEach
    void setUp() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        when(redisTemplate.opsForValue()).thenReturn(values);
        when(redisTemplate.opsForStream()).thenReturn(streams);
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redisTemplate);
        service = new PackingRecommendationService(
                provider, true, Duration.ofHours(4), "test-trigger", new SimpleMeterRegistry());
    }

    @AfterEach
    void answerEveryoneStillWaiting() {
        when(values.get(anyString())).thenReturn(AI_ANSWER);
    }

    @Test
    void requestsAiForEveryoneEvenWhenMorePeopleWaitThanCpuCores() {
        // AI가 답하지 않아 앞사람이 계속 기다려도, 뒷사람의 요청이 밀리지 않아야 한다.
        int people = Runtime.getRuntime().availableProcessors() * 2 + 10;

        for (long courseId = 1; courseId <= people; courseId++) {
            service.stream(requestOf(courseId));
        }

        verify(streams, timeout(5_000).times(people)).add(any(MapRecord.class));
    }

    private PackingRecommendationRequest requestOf(long courseId) {
        return new PackingRecommendationRequest(
                courseId, "테스트산", "테스트 코스", 1000, 3.0, 2.0,
                LocalDateTime.of(2026, 12, 29, 9, 0), null, null, null);
    }
}
