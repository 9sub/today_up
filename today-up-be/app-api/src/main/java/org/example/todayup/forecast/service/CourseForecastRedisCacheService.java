package org.example.todayup.forecast.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.RedisStringCommands;
import org.springframework.data.redis.connection.ReturnType;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.types.Expiration;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class CourseForecastRedisCacheService {

    private final StringRedisTemplate redisTemplate;
    private final CourseForecastCacheProperties properties;
    private final ObjectMapper objectMapper;
    private final Counter hitCounter;
    private final Counter missCounter;
    private final Counter writeCounter;
    private final Counter readErrorCounter;
    private final Counter writeErrorCounter;
    private final Counter lockAcquiredCounter;
    private final Counter lockWaitCounter;
    private final Counter lockFallbackCounter;
    private final Counter lockReleaseCounter;
    private final Counter lockReleaseErrorCounter;

    public CourseForecastRedisCacheService(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            CourseForecastCacheProperties properties,
            MeterRegistry meterRegistry
    ) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.properties = properties;
        this.objectMapper = JsonMapper.builder().findAndAddModules().build();
        this.hitCounter = createCounter(meterRegistry, "hit");
        this.missCounter = createCounter(meterRegistry, "miss");
        this.writeCounter = createCounter(meterRegistry, "write");
        this.readErrorCounter = createCounter(meterRegistry, "read_error");
        this.writeErrorCounter = createCounter(meterRegistry, "write_error");
        this.lockAcquiredCounter = createCounter(meterRegistry, "lock_acquired");
        this.lockWaitCounter = createCounter(meterRegistry, "lock_wait");
        this.lockFallbackCounter = createCounter(meterRegistry, "lock_fallback");
        this.lockReleaseCounter = createCounter(meterRegistry, "lock_release");
        this.lockReleaseErrorCounter = createCounter(meterRegistry, "lock_release_error");
    }

    public Optional<CourseForecastResponse> find(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        if (!isAvailable()) {
            return Optional.empty();
        }

        String cacheKey = createCacheKey(courseId, startDateTime, altitudeCorrection);
        try {
            Optional<CourseForecastResponse> response = readValue(cacheKey);
            if (response.isEmpty()) {
                missCounter.increment();
                log.info("cache=courseForecast result=miss key={}", cacheKey);
                return response;
            }
            hitCounter.increment();
            log.info("cache=courseForecast result=hit key={}", cacheKey);
            return response;
        } catch (RuntimeException | JsonProcessingException exception) {
            readErrorCounter.increment();
            log.debug("cache=courseForecast result=readError key={} reason={}", cacheKey, exception.getMessage());
            return Optional.empty();
        }
    }

    public void put(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection, CourseForecastResponse response) {
        if (!isAvailable() || response == null) {
            return;
        }

        String cacheKey = createCacheKey(courseId, startDateTime, altitudeCorrection);
        try {
            redisTemplate.opsForValue().set(
                    cacheKey,
                    objectMapper.writeValueAsString(response),
                    properties.ttl()
            );
            writeCounter.increment();
            log.info("cache=courseForecast result=write key={} ttlSeconds={}", cacheKey, properties.ttlSeconds());
        } catch (RuntimeException | JsonProcessingException exception) {
            writeErrorCounter.increment();
            log.debug("cache=courseForecast result=writeError key={} reason={}", cacheKey, exception.getMessage());
        }
    }

    public boolean stampedeLockEnabled() {
        return isAvailable() && properties.stampedeLockEnabled();
    }

    public String createLockRequestId() {
        return UUID.randomUUID().toString();
    }

    public boolean tryAcquireLock(
            Long courseId,
            LocalDateTime startDateTime,
            boolean altitudeCorrection,
            String requestId
    ) {
        if (!stampedeLockEnabled()) {
            return false;
        }

        String lockKey = createLockKey(courseId, startDateTime, altitudeCorrection);
        try {
            Boolean acquired = redisTemplate.execute((RedisCallback<Boolean>) connection -> connection.stringCommands().set(
                    lockKey.getBytes(),
                    requestId.getBytes(),
                    Expiration.from(properties.lockTtl()),
                    RedisStringCommands.SetOption.SET_IF_ABSENT
            ));
            if (Boolean.TRUE.equals(acquired)) {
                lockAcquiredCounter.increment();
                log.info("cache=courseForecast lock=acquired key={}", lockKey);
                return true;
            }
            return false;
        } catch (RuntimeException exception) {
            lockFallbackCounter.increment();
            log.debug("cache=courseForecast lock=acquireError key={} reason={}", lockKey, exception.getMessage());
            return false;
        }
    }

    public Optional<CourseForecastResponse> waitForValue(
            Long courseId,
            LocalDateTime startDateTime,
            boolean altitudeCorrection
    ) {
        if (!stampedeLockEnabled()) {
            return Optional.empty();
        }

        String cacheKey = createCacheKey(courseId, startDateTime, altitudeCorrection);
        for (int attempt = 0; attempt < properties.lockWaitRetries(); attempt++) {
            lockWaitCounter.increment();
            log.info("cache=courseForecast lock=wait key={} attempt={}", cacheKey, attempt + 1);
            sleepBeforeRetry();
            try {
                Optional<CourseForecastResponse> response = readValue(cacheKey);
                if (response.isPresent()) {
                    hitCounter.increment();
                    log.info("cache=courseForecast result=hitAfterWait key={}", cacheKey);
                    return response;
                }
            } catch (RuntimeException | JsonProcessingException exception) {
                readErrorCounter.increment();
                log.debug("cache=courseForecast result=waitReadError key={} reason={}", cacheKey, exception.getMessage());
                return Optional.empty();
            }
        }

        lockFallbackCounter.increment();
        log.info("cache=courseForecast lock=fallback key={}", cacheKey);
        return Optional.empty();
    }

    public void releaseLock(
            Long courseId,
            LocalDateTime startDateTime,
            boolean altitudeCorrection,
            String requestId
    ) {
        if (!stampedeLockEnabled()) {
            return;
        }

        String lockKey = createLockKey(courseId, startDateTime, altitudeCorrection);
        byte[] script = """
                if redis.call('get', KEYS[1]) == ARGV[1] then
                  return redis.call('del', KEYS[1])
                else
                  return 0
                end
                """.getBytes();
        try {
            Long released = redisTemplate.execute((RedisCallback<Long>) connection -> connection.scriptingCommands().eval(
                    script,
                    ReturnType.INTEGER,
                    1,
                    lockKey.getBytes(),
                    requestId.getBytes()
            ));
            if (released != null && released > 0) {
                lockReleaseCounter.increment();
            }
        } catch (RuntimeException exception) {
            lockReleaseErrorCounter.increment();
            log.debug("cache=courseForecast lock=releaseError key={} reason={}", lockKey, exception.getMessage());
        }
    }

    private boolean isAvailable() {
        return properties.enabled() && redisTemplate != null;
    }

    private Optional<CourseForecastResponse> readValue(String cacheKey) throws JsonProcessingException {
        String cachedValue = redisTemplate.opsForValue().get(cacheKey);
        if (!StringUtils.hasText(cachedValue)) {
            return Optional.empty();
        }
        return Optional.of(objectMapper.readValue(cachedValue, CourseForecastResponse.class));
    }

    private String createCacheKey(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        return "course-forecast:%s:%s:%s".formatted(courseId, startDateTime, altitudeCorrection);
    }

    private String createLockKey(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        return "lock:" + createCacheKey(courseId, startDateTime, altitudeCorrection);
    }

    private void sleepBeforeRetry() {
        try {
            Thread.sleep(properties.lockWaitMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private Counter createCounter(MeterRegistry meterRegistry, String result) {
        return Counter.builder("todayup_cache_events")
                .tag("cache", "courseForecast")
                .tag("result", result)
                .register(meterRegistry);
    }
}
