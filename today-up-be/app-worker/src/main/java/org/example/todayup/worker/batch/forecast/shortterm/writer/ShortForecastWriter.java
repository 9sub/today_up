package org.example.todayup.worker.batch.forecast.shortterm.writer;

import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class ShortForecastWriter implements ItemWriter<ShortForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(ShortForecastWriter.class);

    @Override
    public void write(Chunk<? extends ShortForecastBatchItem> chunk) {
        log.info("Short forecast writer placeholder received {} grid item(s).", chunk.size());
    }
}
