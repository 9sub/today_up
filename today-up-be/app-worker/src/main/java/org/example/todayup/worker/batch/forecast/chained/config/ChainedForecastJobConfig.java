package org.example.todayup.worker.batch.forecast.chained.config;

import static org.example.todayup.worker.batch.support.BatchNames.Jobs.SCHEDULED_CHAINED_FORECAST_JOB;
import static org.example.todayup.worker.batch.support.BatchNames.Jobs.SCHEDULED_ULTRA_SHORT_FORECAST_JOB;
import static org.example.todayup.worker.batch.support.BatchNames.Jobs.STARTUP_CHAINED_FORECAST_JOB;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_MIDTERM_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_MOUNTAIN_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_ULTRA_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_MIDTERM_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_MOUNTAIN_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_SHORT_FORECAST_STEP;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChainedForecastJobConfig {

    private final JobRepository jobRepository;

    public ChainedForecastJobConfig(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Bean(name = STARTUP_CHAINED_FORECAST_JOB)
    public Job startupChainedForecastJob(
            @Qualifier(STARTUP_SHORT_FORECAST_STEP) Step startupShortForecastStep,
            @Qualifier(STARTUP_MIDTERM_FORECAST_STEP) Step startupMidtermForecastStep,
            @Qualifier(STARTUP_MOUNTAIN_FORECAST_STEP) Step startupMountainForecastStep
    ) {
        return new JobBuilder(STARTUP_CHAINED_FORECAST_JOB, jobRepository)
                .start(startupShortForecastStep)
                .next(startupMidtermForecastStep)
                .next(startupMountainForecastStep)
                .build();
    }

    @Bean(name = SCHEDULED_CHAINED_FORECAST_JOB)
    public Job scheduledChainedForecastJob(
            @Qualifier(SCHEDULED_SHORT_FORECAST_STEP) Step scheduledShortForecastStep,
            @Qualifier(SCHEDULED_MIDTERM_FORECAST_STEP) Step scheduledMidtermForecastStep,
            @Qualifier(SCHEDULED_MOUNTAIN_FORECAST_STEP) Step scheduledMountainForecastStep
    ) {
        return new JobBuilder(SCHEDULED_CHAINED_FORECAST_JOB, jobRepository)
                .start(scheduledShortForecastStep)
                .next(scheduledMidtermForecastStep)
                .next(scheduledMountainForecastStep)
                .build();
    }

    @Bean(name = SCHEDULED_ULTRA_SHORT_FORECAST_JOB)
    public Job scheduledUltraShortForecastJob(
            @Qualifier(SCHEDULED_ULTRA_SHORT_FORECAST_STEP) Step scheduledUltraShortForecastStep
    ) {
        return new JobBuilder(SCHEDULED_ULTRA_SHORT_FORECAST_JOB, jobRepository)
                .start(scheduledUltraShortForecastStep)
                .build();
    }
}
