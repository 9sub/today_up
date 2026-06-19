package org.example.todayup.worker.batch.forecast.shortterm.processor;

import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class ShortForecastProcessor implements ItemProcessor<ForecastGrid, ShortForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(ShortForecastProcessor.class);

    @Override
    public ShortForecastBatchItem process(ForecastGrid grid) {
        log.debug("Short forecast processing is not implemented yet. gridId={}", grid.id());
        return ShortForecastBatchItem.empty(grid);
    }
}
