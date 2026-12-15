package org.example.todayup.worker.batch.forecast.shortterm.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.example.todayup.worker.batch.forecast.shortterm.dto.DailyTemperatureRow;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.ultrashort.mapper.ForecastValueMapper;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.shortterm.ShortForecastApiCaller;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastItem;
import org.junit.jupiter.api.Test;

class ShortForecastProcessorTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    private final ShortForecastApiCaller apiCaller = mock(ShortForecastApiCaller.class);
    private final ShortForecastProcessor processor = new ShortForecastProcessor(
            apiCaller,
            new KmaApiProperties(null, "test-key", null, null, null, null, null, 0, 0),
            new ForecastValueMapper()
    );

    @Test
    void missingLowestTemperatureStaysEmptyInsteadOfZero() {
        when(apiCaller.call(any())).thenReturn(List.of(
                new ShortForecastItem("20261215", "1100", "TMX", DATE, LocalTime.of(15, 0), "7.0", 60, 127)
        ));

        List<DailyTemperatureRow> rows = processor.process(new ForecastGrid(1, 60, 127)).dailyTemperatures();

        assertThat(rows).containsExactly(new DailyTemperatureRow(1, DATE, 7.0, null));
    }
}
