package org.example.todayup.worker.batch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "today-up.worker.scheduling")
public record WorkerSchedulingProperties(
        int poolSize,
        String chainedForecastCron,
        String ultraShortForecastCron,
        String zone
) {
}
