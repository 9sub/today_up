package org.example.todayup.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingRecommendationCacheKeys;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Service
public class PackingRecommendationService {

    private static final long SSE_TIMEOUT_MILLIS = 70_000L;
    private static final int SSE_MAX_ATTEMPTS = 60;
    private static final long SSE_POLL_DELAY_MILLIS = 1_000L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean cacheEnabled;
    private final Duration cacheTtl;
    private final String streamKey;
    private final Counter cacheHitCounter;
    private final Counter cacheMissCounter;
    private final Counter cacheReadErrorCounter;
    private final Counter fallbackCounter;
    private final Counter streamPublishCounter;
    private final Counter streamPublishErrorCounter;

    public PackingRecommendationService(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            @Value("${ai.packing.cache.enabled:true}") boolean cacheEnabled,
            @Value("${ai.packing.cache.ttl:PT4H}") Duration cacheTtl,
            @Value("${ai.packing.stream.key:ai-packing-recommendation-trigger}") String streamKey,
            MeterRegistry meterRegistry
    ) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.objectMapper = JsonMapper.builder().findAndAddModules().build();
        this.cacheEnabled = cacheEnabled;
        this.cacheTtl = cacheTtl;
        this.streamKey = streamKey;
        this.cacheHitCounter = createCounter(meterRegistry, "cache_hit");
        this.cacheMissCounter = createCounter(meterRegistry, "cache_miss");
        this.cacheReadErrorCounter = createCounter(meterRegistry, "cache_read_error");
        this.fallbackCounter = createCounter(meterRegistry, "fallback");
        this.streamPublishCounter = createCounter(meterRegistry, "stream_publish");
        this.streamPublishErrorCounter = createCounter(meterRegistry, "stream_publish_error");
    }

    public PackingRecommendationResponse recommend(PackingRecommendationRequest request) {
        String cacheKey = PackingRecommendationCacheKeys.create(request);
        PackingRecommendationResponse cached = findCachedRecommendation(cacheKey);
        if (cached != null && isResolved(cached)) {
            log.debug("AI packing recommendation cache hit. cacheKey={}", cacheKey);
            return cached;
        }

        if (!isPending(cached)) {
            boolean published = publishAiRecommendationTrigger(cacheKey, request);
            if (published) {
                return createPendingRecommendation();
            }
            fallbackCounter.increment();
            return createErrorRecommendation("AI 준비물 추천 요청을 큐에 등록하지 못했습니다.");
        }

        fallbackCounter.increment();
        return cached;
    }

    public SseEmitter stream(PackingRecommendationRequest request) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        // 대부분 쉬면서 기다리는 일이라, 기다리는 사람마다 가상 스레드를 하나씩 쓴다.
        Thread.startVirtualThread(() -> streamRecommendation(request, emitter));
        return emitter;
    }

    private void streamRecommendation(PackingRecommendationRequest request, SseEmitter emitter) {
        String cacheKey = PackingRecommendationCacheKeys.create(request);
        try {
            PackingRecommendationResponse firstResponse = recommend(request);
            if (!send(emitter, firstResponse)) {
                return;
            }
            if (isResolved(firstResponse)) {
                emitter.complete();
                return;
            }

            for (int attempt = 0; attempt < SSE_MAX_ATTEMPTS; attempt++) {
                Thread.sleep(SSE_POLL_DELAY_MILLIS);
                PackingRecommendationResponse cached = findCachedRecommendation(cacheKey);
                if (cached == null || !isResolved(cached)) {
                    continue;
                }
                send(emitter, cached);
                emitter.complete();
                return;
            }

            send(emitter, createErrorRecommendation("AI 준비물 추천 생성 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."));
            emitter.complete();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            completeWithError(emitter, exception);
        } catch (RuntimeException exception) {
            completeWithError(emitter, exception);
        }
    }

    private PackingRecommendationResponse findCachedRecommendation(String cacheKey) {
        if (!cacheEnabled) {
            return null;
        }
        if (redisTemplate == null) {
            return null;
        }
        try {
            String cachedValue = redisTemplate.opsForValue().get(cacheKey);
            if (!StringUtils.hasText(cachedValue)) {
                cacheMissCounter.increment();
                return null;
            }
            PackingRecommendationResponse response = objectMapper.readValue(cachedValue, PackingRecommendationResponse.class);
            cacheHitCounter.increment();
            return response;
        } catch (RuntimeException | JsonProcessingException exception) {
            cacheReadErrorCounter.increment();
            log.debug("Failed to read AI packing recommendation cache. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
            return null;
        }
    }

    private boolean publishAiRecommendationTrigger(String cacheKey, PackingRecommendationRequest request) {
        if (!cacheEnabled) {
            return false;
        }
        if (redisTemplate == null) {
            return false;
        }
        try {
            redisTemplate.opsForValue().set(
                    cacheKey,
                    objectMapper.writeValueAsString(createPendingRecommendation()),
                    Duration.ofMinutes(2)
            );
            redisTemplate.opsForStream().add(StreamRecords.newRecord()
                    .ofMap(Map.of(
                            "requestId", UUID.randomUUID().toString(),
                            "cacheKey", cacheKey,
                            "cacheTtlSeconds", String.valueOf(cacheTtl.toSeconds()),
                            "request", objectMapper.writeValueAsString(request)
                    ))
                    .withStreamKey(streamKey));
            streamPublishCounter.increment();
            return true;
        } catch (RuntimeException | JsonProcessingException exception) {
            streamPublishErrorCounter.increment();
            log.debug("Failed to publish AI packing recommendation trigger. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
            return false;
        }
    }

    private boolean isResolved(PackingRecommendationResponse response) {
        return response != null && ("AI".equals(response.source()) || "AI_ERROR".equals(response.source()));
    }

    private boolean isPending(PackingRecommendationResponse response) {
        return response != null && "PENDING".equals(response.source());
    }

    private Counter createCounter(MeterRegistry meterRegistry, String result) {
        return Counter.builder("todayup_ai_packing_events")
                .tag("result", result)
                .register(meterRegistry);
    }

    private PackingRecommendationResponse createPendingRecommendation() {
        return new PackingRecommendationResponse(
                "AI 준비물 추천을 생성 중입니다.",
                List.of(),
                List.of(),
                List.of(),
                "PENDING"
        );
    }

    private PackingRecommendationResponse createErrorRecommendation(String message) {
        return new PackingRecommendationResponse(
                message,
                List.of(),
                List.of(),
                List.of(),
                "AI_ERROR"
        );
    }

    private boolean send(SseEmitter emitter, PackingRecommendationResponse response) {
        try {
            emitter.send(SseEmitter.event()
                    .name("recommendation")
                    .data(response));
            return true;
        } catch (IOException | IllegalStateException exception) {
            log.debug("Failed to send AI packing recommendation SSE event. reason={}", exception.getMessage());
            return false;
        }
    }

    private void completeWithError(SseEmitter emitter, Exception exception) {
        try {
            send(emitter, createErrorRecommendation("AI 준비물 추천 스트림 처리에 실패했습니다: " + exception.getMessage()));
            emitter.complete();
        } catch (RuntimeException ignored) {
            emitter.completeWithError(exception);
        }
    }
}
