package org.example.todayup.worker.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.example.todayup.worker.ai.client.OpenAiPackingRecommendationClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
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

    private final StringRedisTemplate redisTemplate;
    private final OpenAiPackingRecommendationClient openAiPackingRecommendationClient;
    private final ObjectMapper objectMapper;
    private final Duration cacheTtl;
    private final String streamKey;
    private final String group;
    private final String consumerName;
    private final Duration pollTimeout;
    private final int batchSize;
    private final Counter eventReadCounter;
    private final Counter aiGenerateAttemptCounter;
    private final Counter aiGenerateSuccessCounter;
    private final Counter aiGenerateErrorCounter;
    private final Counter cacheWriteCounter;
    private final Counter cacheWriteErrorCounter;
    private final Counter ackCounter;

    public PackingRecommendationStreamConsumer(
            StringRedisTemplate redisTemplate,
            OpenAiPackingRecommendationClient openAiPackingRecommendationClient,
            @Value("${ai.packing.cache.ttl:PT4H}") Duration cacheTtl,
            @Value("${ai.packing.stream.key:ai-packing-recommendation-trigger}") String streamKey,
            @Value("${ai.packing.stream.group:ai-packing-workers}") String group,
            @Value("${ai.packing.stream.consumer:worker-1}") String consumerName,
            @Value("${ai.packing.stream.poll-timeout-millis:1000}") long pollTimeoutMillis,
            @Value("${ai.packing.stream.batch-size:10}") int batchSize,
            MeterRegistry meterRegistry
    ) {
        this.redisTemplate = redisTemplate;
        this.openAiPackingRecommendationClient = openAiPackingRecommendationClient;
        this.objectMapper = JsonMapper.builder().findAndAddModules().build();
        this.cacheTtl = cacheTtl;
        this.streamKey = streamKey;
        this.group = group;
        this.consumerName = consumerName;
        this.pollTimeout = Duration.ofMillis(pollTimeoutMillis);
        this.batchSize = batchSize;
        this.eventReadCounter = createCounter(meterRegistry, "stream_read");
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

    @Scheduled(fixedDelayString = "${ai.packing.stream.poll-delay-millis:1000}")
    public void poll() {
        List<MapRecord<String, Object, Object>> records;
        try {
            records = redisTemplate.opsForStream().read(
                    Consumer.from(group, consumerName),
                    StreamReadOptions.empty().count(batchSize).block(pollTimeout),
                    StreamOffset.create(streamKey, ReadOffset.lastConsumed())
            );
        } catch (RedisSystemException exception) {
            if (isNoGroupError(exception)) {
                ensureConsumerGroup();
                return;
            }
            throw exception;
        }
        if (records == null || records.isEmpty()) {
            return;
        }
        for (MapRecord<String, Object, Object> record : records) {
            handleRecord(record);
        }
    }

    private void handleRecord(MapRecord<String, Object, Object> record) {
        Map<Object, Object> value = record.getValue();
        if (value.containsKey("__seed")) {
            acknowledge(record);
            return;
        }
        eventReadCounter.increment();

        String cacheKey = stringValue(value.get("cacheKey"));
        String requestJson = stringValue(value.get("request"));
        if (!StringUtils.hasText(cacheKey) || !StringUtils.hasText(requestJson)) {
            acknowledge(record);
            return;
        }

        try {
            PackingRecommendationRequest request = objectMapper.readValue(requestJson, PackingRecommendationRequest.class);
            aiGenerateAttemptCounter.increment();
            PackingRecommendationResponse recommendation = openAiPackingRecommendationClient.generate(request)
                    .filter(this::isAiRecommendation)
                    .filter(this::hasRecommendation)
                    .orElse(null);
            if (recommendation != null) {
                aiGenerateSuccessCounter.increment();
                cacheRecommendation(cacheKey, recommendation);
            } else {
                cacheRecommendation(cacheKey, createErrorRecommendation("AI 준비물 추천을 생성하지 못했습니다. API 키나 외부 API 응답을 확인하세요."));
            }
            acknowledge(record);
        } catch (RuntimeException | JsonProcessingException exception) {
            aiGenerateErrorCounter.increment();
            log.warn("Failed to process AI packing recommendation stream event. recordId={}, reason={}",
                    record.getId(), exception.getMessage());
            cacheRecommendation(cacheKey, createErrorRecommendation("AI 준비물 추천 외부 API 호출에 실패했습니다: " + exception.getMessage()));
            acknowledge(record);
        }
    }

    private void cacheRecommendation(String cacheKey, PackingRecommendationResponse recommendation) {
        try {
            redisTemplate.opsForValue().set(
                    cacheKey,
                    objectMapper.writeValueAsString(recommendation),
                    cacheTtl
            );
            cacheWriteCounter.increment();
        } catch (RuntimeException | JsonProcessingException exception) {
            cacheWriteErrorCounter.increment();
            log.warn("Failed to write AI packing recommendation cache. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
        }
    }

    private void acknowledge(MapRecord<String, Object, Object> record) {
        redisTemplate.opsForStream().acknowledge(streamKey, group, record.getId());
        ackCounter.increment();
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
