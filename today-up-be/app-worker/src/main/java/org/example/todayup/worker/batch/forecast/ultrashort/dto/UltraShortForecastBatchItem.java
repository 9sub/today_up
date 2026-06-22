package org.example.todayup.worker.batch.forecast.ultrashort.dto;


import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;

import java.util.List;

public record UltraShortForecastBatchItem(
        ForecastGrid grid,
        List<UltraShortForecastRow> forecasts
) {

    public static UltraShortForecastBatchItem empty(ForecastGrid grid){
        return new UltraShortForecastBatchItem(grid, List.of());
    }

}
