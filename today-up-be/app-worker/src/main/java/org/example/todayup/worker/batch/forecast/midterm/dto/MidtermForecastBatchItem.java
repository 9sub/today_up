package org.example.todayup.worker.batch.forecast.midterm.dto;

import java.util.List;

public record MidtermForecastBatchItem(
        MidtermForecastTarget target,
        List<MidtermForecastRow> forecasts
) {

    public static MidtermForecastBatchItem empty(MidtermForecastTarget target) {
        return new MidtermForecastBatchItem(target, List.of());
    }
}
