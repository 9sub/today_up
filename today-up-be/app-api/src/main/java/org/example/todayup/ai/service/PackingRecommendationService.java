package org.example.todayup.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingForecastSnapshot;
import org.example.todayup.ai.PackingRecommendationCacheKeys;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class PackingRecommendationService {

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
        PackingRecommendationResponse fallback = createFallbackRecommendation(request);
        String cacheKey = PackingRecommendationCacheKeys.create(request);
        PackingRecommendationResponse cached = findCachedRecommendation(cacheKey);
        if (cached != null && hasRecommendation(cached)) {
            log.debug("AI packing recommendation cache hit. cacheKey={}", cacheKey);
            return cached;
        }

        publishAiRecommendationTrigger(cacheKey, request);
        fallbackCounter.increment();
        return fallback;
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

    private void publishAiRecommendationTrigger(String cacheKey, PackingRecommendationRequest request) {
        if (!cacheEnabled) {
            return;
        }
        if (redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.opsForStream().add(StreamRecords.newRecord()
                    .ofMap(Map.of(
                            "requestId", UUID.randomUUID().toString(),
                            "cacheKey", cacheKey,
                            "cacheTtlSeconds", String.valueOf(cacheTtl.toSeconds()),
                            "request", objectMapper.writeValueAsString(request)
                    ))
                    .withStreamKey(streamKey));
            streamPublishCounter.increment();
        } catch (RuntimeException | JsonProcessingException exception) {
            streamPublishErrorCounter.increment();
            log.debug("Failed to publish AI packing recommendation trigger. cacheKey={}, reason={}",
                    cacheKey, exception.getMessage());
        }
    }

    private boolean hasRecommendation(PackingRecommendationResponse response) {
        return response != null
                && response.essentials() != null
                && !response.essentials().isEmpty();
    }

    private Counter createCounter(MeterRegistry meterRegistry, String result) {
        return Counter.builder("todayup_ai_packing_events")
                .tag("result", result)
                .register(meterRegistry);
    }

    private PackingRecommendationResponse createFallbackRecommendation(PackingRecommendationRequest request) {
        List<PackingForecastSnapshot> snapshots = StreamSupport.nonNullList(
                request.start(),
                request.arrival(),
                request.descent()
        );
        LinkedHashSet<String> essentials = new LinkedHashSet<>(List.of(
                "등산화",
                "충분한 물",
                "간식",
                "휴대폰 보조배터리"
        ));
        LinkedHashSet<String> optionalItems = new LinkedHashSet<>();
        LinkedHashSet<String> cautionItems = new LinkedHashSet<>();

        boolean hasRain = snapshots.stream().anyMatch(this::hasRain);
        boolean hasStrongWind = snapshots.stream().anyMatch(snapshot -> snapshot.windSpeed() >= 8.0);
        boolean hasWind = snapshots.stream().anyMatch(snapshot -> snapshot.windSpeed() >= 4.0);
        boolean hasCold = snapshots.stream().anyMatch(snapshot -> snapshot.temperature() <= 5.0 || snapshot.apparentTemperature() <= 3.0);
        boolean hasHeat = snapshots.stream().anyMatch(snapshot -> snapshot.temperature() >= 28.0);
        boolean hasHighHumidity = snapshots.stream().anyMatch(snapshot -> snapshot.humidity() >= 85.0);

        if (hasRain) {
            essentials.add("방수 자켓");
            essentials.add("배낭 방수 커버");
            cautionItems.add("강수 예보가 있어 미끄럼 대비가 필요합니다.");
        }
        if (hasWind) {
            essentials.add("방풍 자켓");
        }
        if (hasStrongWind) {
            cautionItems.add("정상이나 능선 구간에서 강한 바람에 주의하세요.");
        }
        if (hasCold) {
            essentials.add("보온 재킷");
            optionalItems.add("장갑");
            cautionItems.add("체감온도가 낮을 수 있어 보온 장비를 준비하세요.");
        }
        if (hasHeat) {
            essentials.add("여분의 물");
            optionalItems.add("모자");
            cautionItems.add("기온이 높아 탈수와 온열 질환에 주의하세요.");
        }
        if (hasHighHumidity) {
            optionalItems.add("여분 양말");
            cautionItems.add("습도가 높아 땀 배출과 노면 미끄러움에 유의하세요.");
        }
        if (request.courseAltitude() >= 1000) {
            optionalItems.add("얇은 겉옷");
        }

        return new PackingRecommendationResponse(
                "현재 예보를 기준으로 산행 기본 장비와 날씨 대응 장비를 추천했어요.",
                new ArrayList<>(essentials),
                new ArrayList<>(optionalItems),
                new ArrayList<>(cautionItems),
                "RULE_BASED"
        );
    }

    private boolean hasRain(PackingForecastSnapshot snapshot) {
        return snapshot.precipitationType() != null
                && !"NONE".equals(snapshot.precipitationType());
    }

    private static final class StreamSupport {

        private StreamSupport() {
        }

        private static List<PackingForecastSnapshot> nonNullList(PackingForecastSnapshot... snapshots) {
            List<PackingForecastSnapshot> result = new ArrayList<>();
            for (PackingForecastSnapshot snapshot : snapshots) {
                if (snapshot != null) {
                    result.add(snapshot);
                }
            }
            return result;
        }
    }
}
