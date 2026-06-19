package org.example.todayup.worker.batch.forecast.shortterm.dto;

import java.util.List;

public record ShortForecastBatchItem(
        ForecastGrid grid,
        List<Object> forecasts
) {

    public static ShortForecastBatchItem empty(ForecastGrid grid) {
        return new ShortForecastBatchItem(grid, List.of());
    }
}
