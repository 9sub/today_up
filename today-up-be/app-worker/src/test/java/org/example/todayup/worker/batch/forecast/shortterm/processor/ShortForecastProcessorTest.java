package org.example.todayup.worker.batch.forecast.shortterm.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.example.todayup.forecast.domain.PrecipitationType;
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

    @Test
    void precipitationTypeFollowsKmaCodeInsteadOfAmounts() {
        assertThat(precipitationTypeOf("3", "1mm 미만", "0.5cm미만")).isEqualTo(PrecipitationType.SNOW);
        assertThat(precipitationTypeOf("2", "1mm 미만", "적설없음")).isEqualTo(PrecipitationType.SLEET);
        assertThat(precipitationTypeOf("4", "1.0mm", "적설없음")).isEqualTo(PrecipitationType.SHOWER);
        assertThat(precipitationTypeOf("0", "강수없음", "적설없음")).isEqualTo(PrecipitationType.NONE);
    }

    @Test
    void precipitationTypeFallsBackToAmountsWhenKmaCodeIsMissing() {
        assertThat(precipitationTypeOf(null, "1.0mm", "적설없음")).isEqualTo(PrecipitationType.RAIN);
    }

    private PrecipitationType precipitationTypeOf(String code, String precipitation, String snowAccumulation) {
        List<ShortForecastItem> items = new ArrayList<>(List.of(
                item("TMP", "0"),
                item("PCP", precipitation),
                item("SNO", snowAccumulation)
        ));
        if (code != null) {
            items.add(item("PTY", code));
        }
        when(apiCaller.call(any())).thenReturn(items);
        return processor.process(new ForecastGrid(1, 60, 127)).forecasts().getFirst().precipitationType();
    }

    private ShortForecastItem item(String category, String value) {
        return new ShortForecastItem("20261215", "1100", category, DATE, LocalTime.of(15, 0), value, 60, 127);
    }
}
