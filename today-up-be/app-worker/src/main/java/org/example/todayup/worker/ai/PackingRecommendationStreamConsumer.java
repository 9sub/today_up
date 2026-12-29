package org.example.todayup.worker.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.example.todayup.worker.ai.client.ClaudePackingRecommendationClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
public class PackingRecommendationStreamConsumer {

    private static final Duration RECLAIM_INTERVAL = Duration.ofSeconds(30);
    private static final int MAX_DELIVERIES = 3;

    private final StringRedisTemplate redisTemplate;
    private final ClaudePackingRecommendationClient claudePackingRecommendationClient;
    private final ObjectMapper objectMapper;
    private final Duration cacheTtl;
    private final Duration errorCacheTtl;
    private final String streamKey;
    private final String group;
    private final String consumerName;
    private final Duration pollTimeout;
    private final Duration reclaimIdle;
    /** AI를 불러도 되는 자리. 동시에 부르는 수를 제한한다. */
    private final Semaphore slots;
    private final Counter eventReadCounter;
    private final Counter aiGenerateSkipCounter;
    private final Counter aiGenerateAttemptCounter;
    private final Counter aiGenerateSuccessCounter;
    private final Counter aiGenerateErrorCounter;
    private final Counter cacheWriteCounter;
    private final Counter cacheWriteErrorCounter;
    private final Counter ackCounter;
    private Instant nextReclaimAt = Instant.MIN;

    public PackingRecommendationStreamConsumer(
            StringRedisTemplate redisTemplate,
            ClaudePackingRecommendationClient claudePackingRecommendationClient,
            @Value("${ai.packing.cache.ttl:PT4H}") Duration cacheTtl,
            @Value("${ai.packing.cache.error-ttl:PT1M}") Duration errorCacheTtl,
            @Value("${ai.packing.stream.key:ai-packing-recommendation-trigger}") String streamKey,
            @Value("${ai.packing.stream.group:ai-packing-workers}") String group,
            @Value("${ai.packing.stream.consumer:worker-1}") String consumerName,
            @Value("${ai.packing.stream.poll-timeout-millis:1000}") long pollTimeoutMillis,
            @Value("${ai.packing.stream.concurrency:5}") int concurrency,
            @Value("${ai.packing.stream.reclaim-idle:PT2M}") Duration reclaimIdle,
            MeterRegistry meterRegistry
    ) {
        this.redisTemplate = redisTemplate;
        this.claudePackingRecommendationClient = claudePackingRecommendationClient;
        this.objectMapper = JsonMapper.builder().findAndAddModules().build();
        this.cacheTtl = cacheTtl;
        this.errorCacheTtl = errorCacheTtl;
        this.streamKey = streamKey;
        this.group = group;
        this.consumerName = consumerName;
        this.pollTimeout = Duration.ofMillis(pollTimeoutMillis);
        this.slots = new Semaphore(concurrency);
        this.reclaimIdle = reclaimIdle;
        this.eventReadCounter = createCounter(meterRegistry, "stream_read");
        this.aiGenerateSkipCounter = createCounter(meterRegistry, "ai_generate_skip");
        this.aiGenerateAttemptCounter = createCounter(meterRegistry, "ai_generate_attempt");
        this.aiGenerateSuccessCounter = createCounter(meterRegistry, "ai_generate_success");
        this.aiGenerateErrorCounter = createCounter(meterRegistry, "ai_generate_error");
        this.cacheWriteCounter = createCounter(meterRegistry, "cache_write");
        this.cacheWriteErrorCounter = createCounter(meterRegistry, "cache_write_error");
        this.ackCounter = createCounter(meterRegistry, "stream_ack");
    }

    @PostConstruct
    void ensureConsumerGroup() {
        try {
            RecordId seedRecordId = redisTemplate.opsForStream().add(
                    MapRecord.create(streamKey, Map.of("__seed", "true"))
            );
            try {
                redisTemplate.opsForStream().createGroup(streamKey, ReadOffset.from("0-0"), group);
            } catch (InvalidDataAccessApiUsageException exception) {
                if (!String.valueOf(exception.getMessage()).contains("BUSYGROUP")) {
                    throw exception;
                }
            }
            if (seedRecordId != null) {
                redisTemplate.opsForStream().delete(streamKey, seedRecordId);
            }
        } catch (RuntimeException exception) {
            log.warn("Failed to ensure Redis stream consumer group. streamKey={}, group={}, reason={}",
                    streamKey, group, exception.getMessage());
        }
    }

    /** 빈자리가 날 때까지 기다렸다가, 빈자리 수만큼만 요청을 꺼내 동시에 처리한다. */
    @Scheduled(fixedDelayString = "${ai.packing.stream.poll-delay-millis:100}")
    public void poll() throws InterruptedException {
        slots.acquire();
        int freeSlots = 1 + slots.drainPermits();
        int started = 0;
        try {
            for (MapRecord<String, Object, Object> record : takeRecords(freeSlots)) {
                startInSlot(record);
                started++;
            }
        } finally {
            slots.release(freeSlots - started);
        }
    }

    private void startInSlot(MapRecord<String, Object, Object> record) {
        Thread.startVirtualThread(() -> {
            try {
                handleRecord(record);
            } catch (RuntimeException exception) {
                log.warn("AI packing recommendation request is left unfinished and will be retried. recordId={}, reason={}",
                        record.getId(), exception.getMessage());
            } finally {
                slots.release();
            }
        });
    }

    private List<MapRecord<String, Object, Object>> takeRecords(int count) {
        try {
            if (!Instant.now().isBefore(nextReclaimAt)) {
                nextReclaimAt = Instant.now().plus(RECLAIM_INTERVAL);
                List<MapRecord<String, Object, Object>> unfinished = claimUnfinishedRecords(count);
                if (!unfinished.isEmpty()) {
                    return unfinished;
                }
            }
            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().read(
                    Consumer.from(group, consumerName),
                    StreamReadOptions.empty().count(count).block(pollTimeout),
                    StreamOffset.create(streamKey, ReadOffset.lastConsumed())
            );
            return records == null ? List.of() : records;
        } catch (RedisSystemException exception) {
            if (isNoGroupError(exception)) {
                ensureConsumerGroup();
                return List.of();
            }
            throw exception;
        }
    }

    /** 꺼내 간 서버가 꺼져서 끝나지 않은 요청을 가져온다. 계속 끝나지 않는 요청은 지운다. */
    private List<MapRecord<String, Object, Object>> claimUnfinishedRecords(int count) {
        List<RecordId> retryIds = new ArrayList<>();
        for (PendingMessage message : redisTemplate.opsForStream()
                .pending(streamKey, group, Range.unbounded(), count, reclaimIdle)) {
            if (message.getTotalDeliveryCount() >= MAX_DELIVERIES) {
                log.warn("Give up AI packing recommendation request. recordId={}, deliveries={}",
                        message.getId(), message.getTotalDeliveryCount());
                finish(message.getId());
            } else {
                retryIds.add(message.getId());
            }
        }
        if (retryIds.isEmpty()) {
            return List.of();
        }
        return redisTemplate.opsForStream()
                .claim(streamKey, group, consumerName, reclaimIdle, retryIds.toArray(RecordId[]::new));
    }

    private void handleRecord(MapRecord<String, Object, Object> record) {
        Map<Object, Object> value = record.getValue();
        if (value.containsKey("__seed")) {
            finish(record.getId());
            return;
        }
        eventReadCounter.increment();

        String cacheKey = stringValue(value.get("cacheKey"));
        String requestJson = stringValue(value.get("request"));
        if (!StringUtils.hasText(cacheKey) || !StringUtils.hasText(requestJson)) {
            finish(record.getId());
            return;
        }

        if (hasSavedAnswer(cacheKey)) {
            aiGenerateSkipCounter.increment();
            finish(record.getId());
            return;
        }
        markPending(cacheKey);

        // 결과를 저장하지 못했으면 완료로 표시하지 않고 남겨 두어 나중에 다시 처리한다.
        if (cacheRecommendation(cacheKey, generateRecommendation(record.getId(), requestJson))) {
            finish(record.getId());
        }
    }

    /** 요청이 밀린 사이 같은 추천이 이미 만들어졌는지 본다. 실패한 결과는 다시 만든다. */
    private boolean hasSavedAnswer(String cacheKey) {
        String saved = redisTemplate.opsForValue().get(cacheKey);
        if (!StringUtils.hasText(saved)) {
            return false;
        }
        try {
            return isAiRecommendation(objectMapper.readValue(saved, PackingRecommendationResponse.class));
        } catch (JsonProcessingException exception) {
            return false;
        }
    }

    /** 요청이 밀려 "만드는 중" 표시가 사라졌거나 곧 사라질 수 있으므로, AI를 부르기 직전에 시간을 새로 준다. */
    private void markPending(String cacheKey) {
        try {
            redisTemplate.opsForValue().set(
                    cacheKey,
                    objectMapper.writeValueAsString(PackingRecommendationResponse.pending()),
                    PackingRecommendationResponse.PENDING_TTL
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private PackingRecommendationResponse generateRecommendation(RecordId recordId, String requestJson) {
        try {
            PackingRecommendationRequest request = objectMapper.readValue(requestJson, PackingRecommendationRequest.class);
            aiGenerateAttemptCounter.increment();
            PackingRecommendationResponse recommendation = claudePackingRecommendationClient.generate(request)
                    .filter(this::isAiRecommendation)
                    .filter(this::hasRecommendation)
                    .orElse(null);
            if (recommendation == null) {
                return createErrorRecommendation("AI 준비물 추천을 생성하지 못했습니다. API 키나 외부 API 응답을 확인하세요.");
            }
            aiGenerateSuccessCounter.increment();
            return recommendation;
        } catch (RuntimeException | JsonProcessingException exception) {
            aiGenerateErrorCounter.increment();
            log.warn("Failed to process AI packing recommendation stream event. recordId={}, reason={}",
                    recordId, exception.getMessage());
            return createErrorRecommendation("AI 준비물 추천 외부 API 호출에 실패했습니다: " + exception.getMessage());
        }
    }

    private boolean cacheRecommendation(String cacheKey, PackingRecommendationResponse recommendation) {
        try {
            redisTemplate.opsForValue().set(
                    cacheKey,
                    objectMapper.writeValueAsString(recommendation),
                    isAiRecommendation(recommendation) ? cacheTtl : errorCacheTtl
            );
            cacheWriteCounter.increment();
            return true;
        } catch (RuntimeException | JsonProcessingException exception) {
            cacheWriteErrorCounter.increment();
            log.warn("Failed to write AI packing recommendation cache. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
            return false;
        }
    }

    /** 완료 표시만으로는 요청이 스트림에서 없어지지 않으므로 지우기까지 한다. */
    private void finish(RecordId recordId) {
        redisTemplate.opsForStream().acknowledge(streamKey, group, recordId);
        ackCounter.increment();
        redisTemplate.opsForStream().delete(streamKey, recordId);
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean isNoGroupError(RuntimeException exception) {
        return String.valueOf(exception.getMessage()).contains("NOGROUP")
                || String.valueOf(exception.getCause()).contains("NOGROUP");
    }

    private boolean isAiRecommendation(PackingRecommendationResponse response) {
        return response != null && "AI".equals(response.source());
    }

    private boolean hasRecommendation(PackingRecommendationResponse response) {
        return response != null
                && response.essentials() != null
                && !response.essentials().isEmpty();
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

    private Counter createCounter(MeterRegistry meterRegistry, String result) {
        return Counter.builder("todayup_ai_packing_events")
                .tag("result", result)
                .register(meterRegistry);
    }
}
