package org.example.todayup.worker.batch.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(WorkerSchedulingProperties.class)
public class SchedulingConfig implements SchedulingConfigurer {

    private final WorkerSchedulingProperties properties;

    public SchedulingConfig(WorkerSchedulingProperties properties) {
        this.properties = properties;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        ThreadPoolTaskScheduler taskScheduler = new ThreadPoolTaskScheduler();
        taskScheduler.setPoolSize(properties.poolSize());
        taskScheduler.setThreadNamePrefix("today-up-worker-");
        taskScheduler.initialize();
        taskRegistrar.setScheduler(taskScheduler);
    }
}
