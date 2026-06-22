package org.example.todayup.worker.batch.forecast.shortterm.dto;

import java.util.List;

public record ShortForecastBatchItem(
        ForecastGrid grid,
        List<ShortForecastRow> forecasts,
        List<DailyTemperatureRow> dailyTemperatures
) {

    public ShortForecastBatchItem(ForecastGrid grid, List<ShortForecastRow> forecasts) {
        this(grid, forecasts, List.of());
    }

    public static ShortForecastBatchItem empty(ForecastGrid grid) {
        return new ShortForecastBatchItem(grid, List.of(), List.of());
    }
}
