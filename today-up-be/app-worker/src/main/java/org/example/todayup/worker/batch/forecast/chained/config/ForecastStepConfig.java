package org.example.todayup.worker.batch.forecast.chained.config;

import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_MOUNTAIN_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_ULTRA_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_MOUNTAIN_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_ULTRA_SHORT_FORECAST_STEP;

import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.shortterm.processor.ShortForecastProcessor;
import org.example.todayup.worker.batch.forecast.shortterm.reader.ShortForecastReader;
import org.example.todayup.worker.batch.forecast.shortterm.writer.ShortForecastWriter;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.ultrashort.processor.UltraShortForecastProcessor;
import org.example.todayup.worker.batch.forecast.ultrashort.reader.UltraShortForecastReader;
import org.example.todayup.worker.batch.forecast.ultrashort.writer.UltraShortForecastWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.JobScope;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class ForecastStepConfig {

    private static final Logger log = LoggerFactory.getLogger(ForecastStepConfig.class);
    private static final int SHORT_FORECAST_CHUNK_SIZE = 20;
    private static final int ULTRA_SHORT_FORECAST_CHUNK_SIZE = 20;

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final ShortForecastReader shortForecastReader;
    private final ShortForecastProcessor shortForecastProcessor;
    private final ShortForecastWriter shortForecastWriter;
    private final UltraShortForecastReader ultraShortForecastReader;
    private final UltraShortForecastProcessor ultraShortForecastProcessor;
    private final UltraShortForecastWriter ultraShortForecastWriter;

    public ForecastStepConfig(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            ShortForecastReader shortForecastReader,
            ShortForecastProcessor shortForecastProcessor,
            ShortForecastWriter shortForecastWriter,
            UltraShortForecastReader ultraShortForecastReader,
            UltraShortForecastProcessor ultraShortForecastProcessor,
            UltraShortForecastWriter ultraShortForecastWriter
    ) {
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.shortForecastReader = shortForecastReader;
        this.shortForecastProcessor = shortForecastProcessor;
        this.shortForecastWriter = shortForecastWriter;
        this.ultraShortForecastReader = ultraShortForecastReader;
        this.ultraShortForecastProcessor = ultraShortForecastProcessor;
        this.ultraShortForecastWriter = ultraShortForecastWriter;
    }

    @Bean(name = STARTUP_SHORT_FORECAST_STEP)
    @JobScope
    public Step startupShortForecastStep() {
        return shortForecastStep(STARTUP_SHORT_FORECAST_STEP);
    }

    @Bean(name = SCHEDULED_SHORT_FORECAST_STEP)
    @JobScope
    public Step scheduledShortForecastStep() {
        return shortForecastStep(SCHEDULED_SHORT_FORECAST_STEP);
    }

    @Bean(name = STARTUP_ULTRA_SHORT_FORECAST_STEP)
    @JobScope
    public Step startupUltraShortForecastStep() {
        return ultraShortForecastStep(STARTUP_ULTRA_SHORT_FORECAST_STEP);
    }

    @Bean(name = SCHEDULED_ULTRA_SHORT_FORECAST_STEP)
    @JobScope
    public Step scheduledUltraShortForecastStep() {
        return ultraShortForecastStep(SCHEDULED_ULTRA_SHORT_FORECAST_STEP);
    }

    @Bean(name = STARTUP_MOUNTAIN_FORECAST_STEP)
    public Step startupMountainForecastStep() {
        return placeholderStep(STARTUP_MOUNTAIN_FORECAST_STEP);
    }

    @Bean(name = SCHEDULED_MOUNTAIN_FORECAST_STEP)
    public Step scheduledMountainForecastStep() {
        return placeholderStep(SCHEDULED_MOUNTAIN_FORECAST_STEP);
    }

    private Step placeholderStep(String stepName) {
        return new StepBuilder(stepName, jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    log.info("Skipping {} until forecast migration is implemented.", stepName);
                    return RepeatStatus.FINISHED;
                }, transactionManager)
                .build();
    }

    private Step shortForecastStep(String stepName) {
        return new StepBuilder(stepName, jobRepository)
                .<ForecastGrid, ShortForecastBatchItem>chunk(SHORT_FORECAST_CHUNK_SIZE)
                .transactionManager(transactionManager)
                .reader(shortForecastReader)
                .processor(shortForecastProcessor)
                .writer(shortForecastWriter)
                .build();
    }

    private Step ultraShortForecastStep(String stepName) {
        return new StepBuilder(stepName, jobRepository)
                .<ForecastGrid, UltraShortForecastBatchItem>chunk(ULTRA_SHORT_FORECAST_CHUNK_SIZE)
                .transactionManager(transactionManager)
                .reader(ultraShortForecastReader)
                .processor(ultraShortForecastProcessor)
                .writer(ultraShortForecastWriter)
                .build();
    }
}
