package org.example.todayup.worker.batch.forecast.chained.scheduler;

import static org.example.todayup.worker.batch.support.BatchNames.Jobs.SCHEDULED_CHAINED_FORECAST_JOB;
import static org.example.todayup.worker.batch.support.BatchNames.Jobs.SCHEDULED_ULTRA_SHORT_FORECAST_JOB;
import static org.example.todayup.worker.batch.support.BatchNames.Jobs.STARTUP_CHAINED_FORECAST_JOB;

import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class ChainedForecastJobScheduler {

    private static final Logger log = LoggerFactory.getLogger(ChainedForecastJobScheduler.class);

    private final JobOperator jobOperator;
    private final Job startupChainedForecastJob;
    private final Job scheduledChainedForecastJob;
    private final Job scheduledUltraShortForecastJob;

    public ChainedForecastJobScheduler(
            JobOperator jobOperator,
            @Qualifier(STARTUP_CHAINED_FORECAST_JOB) Job startupChainedForecastJob,
            @Qualifier(SCHEDULED_CHAINED_FORECAST_JOB) Job scheduledChainedForecastJob,
            @Qualifier(SCHEDULED_ULTRA_SHORT_FORECAST_JOB) Job scheduledUltraShortForecastJob
    ) {
        this.jobOperator = jobOperator;
        this.startupChainedForecastJob = startupChainedForecastJob;
        this.scheduledChainedForecastJob = scheduledChainedForecastJob;
        this.scheduledUltraShortForecastJob = scheduledUltraShortForecastJob;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void runJobOnStartup() {
        try {
            JobParameters parameters = new JobParametersBuilder()
                    .addString("startupAt", LocalDateTime.now().toString())
                    .toJobParameters();
            JobExecution execution = jobOperator.start(startupChainedForecastJob, parameters);
            log.info("Startup chained forecast job finished with status={}", execution.getStatus());
        } catch (Exception exception) {
            log.error("Failed to run startup chained forecast job.", exception);
        }
    }

    @Scheduled(
            cron = "${today-up.worker.scheduling.chained-forecast-cron}",
            zone = "${today-up.worker.scheduling.zone}"
    )
    public void runScheduledJob() throws Exception {
        JobParameters parameters = new JobParametersBuilder()
                .addString("scheduledAt", LocalDateTime.now().toString())
                .addLong("unique", System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobOperator.start(scheduledChainedForecastJob, parameters);
        log.info("Scheduled chained forecast job finished with status={}", execution.getStatus());
    }

    @Scheduled(
            cron = "${today-up.worker.scheduling.ultra-short-forecast-cron}",
            zone = "${today-up.worker.scheduling.zone}"
    )
    public void runUltraShortForecastJob() throws Exception {
        JobParameters parameters = new JobParametersBuilder()
                .addString("scheduledAt", LocalDateTime.now().toString())
                .addLong("unique", System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobOperator.start(scheduledUltraShortForecastJob, parameters);
        log.info("Scheduled ultra short forecast job finished with status={}", execution.getStatus());
    }

}
