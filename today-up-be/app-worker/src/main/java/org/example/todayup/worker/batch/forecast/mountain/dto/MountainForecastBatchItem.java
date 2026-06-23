package org.example.todayup.worker.batch.forecast.mountain.dto;

import java.util.List;

public record MountainForecastBatchItem(
        MountainForecastTarget target,
        List<MountainForecastRow> forecasts,
        List<SunTimeRow> sunTimes
) {

    public static MountainForecastBatchItem empty(MountainForecastTarget target) {
        return new MountainForecastBatchItem(target, List.of(), List.of());
    }
}
