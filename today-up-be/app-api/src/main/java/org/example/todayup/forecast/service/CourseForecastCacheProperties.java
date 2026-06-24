package org.example.todayup.forecast.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "redis.cache")
public record CourseForecastCacheProperties(
        boolean enabled,
        boolean stampedeLockEnabled,
        long ttlSeconds,
        long lockTtlMillis,
        int lockWaitRetries,
        long lockWaitMillis
) {

    public CourseForecastCacheProperties {
        if (ttlSeconds <= 0) {
            ttlSeconds = 300;
        }
        if (lockTtlMillis <= 0) {
            lockTtlMillis = 3000;
        }
        if (lockWaitRetries <= 0) {
            lockWaitRetries = 10;
        }
        if (lockWaitMillis <= 0) {
            lockWaitMillis = 80;
        }
    }

    public Duration ttl() {
        return Duration.ofSeconds(ttlSeconds);
    }

    public Duration lockTtl() {
        return Duration.ofMillis(lockTtlMillis);
    }
}
