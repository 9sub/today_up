package org.example.todayup.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingRecommendationCacheKeys;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Service
public class PackingRecommendationService {

    private static final long SSE_TIMEOUT_MILLIS = 70_000L;
    private static final int SSE_MAX_ATTEMPTS = 60;
    private static final long SSE_POLL_DELAY_MILLIS = 1_000L;

    /**
     * "만드는 중" 표시가 없을 때만 표시를 남기고 AI 요청을 등록한다. 먼저 온 한 명만 1을 받는다.
     * 표시와 등록을 한 번에 실행해, 그 사이에 서버가 꺼져 표시만 남는 일을 막는다.
     */
    private static final RedisScript<Long> REQUEST_ONCE = new DefaultRedisScript<>("""
            if not redis.call('SET', KEYS[1], ARGV[1], 'NX', 'EX', ARGV[2]) then
              return 0
            end
            local added = redis.pcall('XADD', KEYS[2], '*',
              'requestId', ARGV[3], 'cacheKey', KEYS[1], 'cacheTtlSeconds', ARGV[4], 'request', ARGV[5])
            if type(added) == 'table' and added.err then
              redis.call('DEL', KEYS[1])
              return added
            end
            return 1
            """, Long.class);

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
    private final Counter streamPublishDuplicateCounter;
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
        this.streamPublishDuplicateCounter = createCounter(meterRegistry, "stream_publish_duplicate");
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
            if (requestAiOnce(cacheKey, request)) {
                return PackingRecommendationResponse.pending();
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
        } catch (JsonProcessingException exception) {
            // 읽을 수 없는 값이 남아 있으면 새 요청을 등록하지 못하므로 지운다.
            cacheReadErrorCounter.increment();
            log.warn("Delete unreadable AI packing recommendation cache. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
            redisTemplate.delete(cacheKey);
            return null;
        } catch (RuntimeException exception) {
            cacheReadErrorCounter.increment();
            log.debug("Failed to read AI packing recommendation cache. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
            return null;
        }
    }

    /** 같은 추천을 여러 명이 동시에 원해도 AI 요청은 한 번만 등록한다. 이미 등록돼 있어도 true를 돌려준다. */
    private boolean requestAiOnce(String cacheKey, PackingRecommendationRequest request) {
        if (!cacheEnabled) {
            return false;
        }
        if (redisTemplate == null) {
            return false;
        }
        try {
            Long registered = redisTemplate.execute(
                    REQUEST_ONCE,
                    List.of(cacheKey, streamKey),
                    objectMapper.writeValueAsString(PackingRecommendationResponse.pending()),
                    String.valueOf(PackingRecommendationResponse.PENDING_TTL.toSeconds()),
                    UUID.randomUUID().toString(),
                    String.valueOf(cacheTtl.toSeconds()),
                    objectMapper.writeValueAsString(request)
            );
            if (Long.valueOf(1).equals(registered)) {
                streamPublishCounter.increment();
            } else {
                streamPublishDuplicateCounter.increment();
            }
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
