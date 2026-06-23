package org.example.todayup.worker.batch.forecast.chained.config;

import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_MOUNTAIN_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_MIDTERM_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.SCHEDULED_ULTRA_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_MOUNTAIN_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_MIDTERM_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_SHORT_FORECAST_STEP;
import static org.example.todayup.worker.batch.support.BatchNames.Steps.STARTUP_ULTRA_SHORT_FORECAST_STEP;

import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastBatchItem;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastTarget;
import org.example.todayup.worker.batch.forecast.midterm.processor.MidtermForecastProcessor;
import org.example.todayup.worker.batch.forecast.midterm.reader.MidtermForecastReader;
import org.example.todayup.worker.batch.forecast.midterm.writer.MidtermForecastWriter;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastBatchItem;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastTarget;
import org.example.todayup.worker.batch.forecast.mountain.processor.MountainForecastProcessor;
import org.example.todayup.worker.batch.forecast.mountain.reader.MountainForecastReader;
import org.example.todayup.worker.batch.forecast.mountain.writer.MountainForecastWriter;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.shortterm.processor.ShortForecastProcessor;
import org.example.todayup.worker.batch.forecast.shortterm.reader.ShortForecastReader;
import org.example.todayup.worker.batch.forecast.shortterm.writer.ShortForecastWriter;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.ultrashort.processor.UltraShortForecastProcessor;
import org.example.todayup.worker.batch.forecast.ultrashort.reader.UltraShortForecastReader;
import org.example.todayup.worker.batch.forecast.ultrashort.writer.UltraShortForecastWriter;
import org.springframework.batch.core.configuration.annotation.JobScope;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.Step;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class ForecastStepConfig {

    private static final int SHORT_FORECAST_CHUNK_SIZE = 20;
    private static final int ULTRA_SHORT_FORECAST_CHUNK_SIZE = 20;
    private static final int MOUNTAIN_FORECAST_CHUNK_SIZE = 10;
    private static final int MIDTERM_FORECAST_CHUNK_SIZE = 10;

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final ShortForecastReader shortForecastReader;
    private final ShortForecastProcessor shortForecastProcessor;
    private final ShortForecastWriter shortForecastWriter;
    private final UltraShortForecastReader ultraShortForecastReader;
    private final UltraShortForecastProcessor ultraShortForecastProcessor;
    private final UltraShortForecastWriter ultraShortForecastWriter;
    private final MountainForecastReader mountainForecastReader;
    private final MountainForecastProcessor mountainForecastProcessor;
    private final MountainForecastWriter mountainForecastWriter;
    private final MidtermForecastReader midtermForecastReader;
    private final MidtermForecastProcessor midtermForecastProcessor;
    private final MidtermForecastWriter midtermForecastWriter;

    public ForecastStepConfig(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            ShortForecastReader shortForecastReader,
            ShortForecastProcessor shortForecastProcessor,
            ShortForecastWriter shortForecastWriter,
            UltraShortForecastReader ultraShortForecastReader,
            UltraShortForecastProcessor ultraShortForecastProcessor,
            UltraShortForecastWriter ultraShortForecastWriter,
            MountainForecastReader mountainForecastReader,
            MountainForecastProcessor mountainForecastProcessor,
            MountainForecastWriter mountainForecastWriter,
            MidtermForecastReader midtermForecastReader,
            MidtermForecastProcessor midtermForecastProcessor,
            MidtermForecastWriter midtermForecastWriter
    ) {
        this.jobRepository = jobRepository;
        this.transactionManager = transactionManager;
        this.shortForecastReader = shortForecastReader;
        this.shortForecastProcessor = shortForecastProcessor;
        this.shortForecastWriter = shortForecastWriter;
        this.ultraShortForecastReader = ultraShortForecastReader;
        this.ultraShortForecastProcessor = ultraShortForecastProcessor;
        this.ultraShortForecastWriter = ultraShortForecastWriter;
        this.mountainForecastReader = mountainForecastReader;
        this.mountainForecastProcessor = mountainForecastProcessor;
        this.mountainForecastWriter = mountainForecastWriter;
        this.midtermForecastReader = midtermForecastReader;
        this.midtermForecastProcessor = midtermForecastProcessor;
        this.midtermForecastWriter = midtermForecastWriter;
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
    @JobScope
    public Step startupMountainForecastStep() {
        return mountainForecastStep(STARTUP_MOUNTAIN_FORECAST_STEP);
    }

    @Bean(name = SCHEDULED_MOUNTAIN_FORECAST_STEP)
    @JobScope
    public Step scheduledMountainForecastStep() {
        return mountainForecastStep(SCHEDULED_MOUNTAIN_FORECAST_STEP);
    }

    @Bean(name = STARTUP_MIDTERM_FORECAST_STEP)
    @JobScope
    public Step startupMidtermForecastStep() {
        return midtermForecastStep(STARTUP_MIDTERM_FORECAST_STEP);
    }

    @Bean(name = SCHEDULED_MIDTERM_FORECAST_STEP)
    @JobScope
    public Step scheduledMidtermForecastStep() {
        return midtermForecastStep(SCHEDULED_MIDTERM_FORECAST_STEP);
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

    private Step mountainForecastStep(String stepName) {
        return new StepBuilder(stepName, jobRepository)
                .<MountainForecastTarget, MountainForecastBatchItem>chunk(MOUNTAIN_FORECAST_CHUNK_SIZE)
                .transactionManager(transactionManager)
                .reader(mountainForecastReader)
                .processor(mountainForecastProcessor)
                .writer(mountainForecastWriter)
                .build();
    }

    private Step midtermForecastStep(String stepName) {
        return new StepBuilder(stepName, jobRepository)
                .<MidtermForecastTarget, MidtermForecastBatchItem>chunk(MIDTERM_FORECAST_CHUNK_SIZE)
                .transactionManager(transactionManager)
                .reader(midtermForecastReader)
                .processor(midtermForecastProcessor)
                .writer(midtermForecastWriter)
                .build();
    }

}
