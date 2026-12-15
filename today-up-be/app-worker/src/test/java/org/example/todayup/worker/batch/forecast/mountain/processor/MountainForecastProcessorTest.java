package org.example.todayup.worker.batch.forecast.mountain.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastTarget;
import org.example.todayup.worker.batch.forecast.ultrashort.mapper.ForecastValueMapper;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.mountain.MountainForecastApiCaller;
import org.example.todayup.worker.kma.mountain.dto.response.MountainForecastItem;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class MountainForecastProcessorTest {

    private static final LocalDate FORECAST_DATE = LocalDate.of(2026, 12, 15);
    private static final MountainForecastTarget TARGET = new MountainForecastTarget(6L, 40, 1);

    private final MountainForecastApiCaller apiCaller = mock(MountainForecastApiCaller.class);
    private final MountainForecastProcessor processor = new MountainForecastProcessor(
            apiCaller,
            new KmaApiProperties(null, "test-key", null, null, null, null, null, 0, 0),
            new ForecastValueMapper()
    );

    @Test
    void ignoresSunriseAndSunset() {
        when(apiCaller.call(any())).thenReturn(List.of(
                item("TMP", "-3"), item("SRE", " 07:40"), item("SSE", " 17:40")
        ));

        assertThat(processor.process(TARGET).forecasts())
                .singleElement()
                .satisfies(forecast -> assertThat(forecast.temperature()).isEqualTo(-3.0));
    }

    @Test
    void retriesWhenRequestFails() {
        when(apiCaller.call(any()))
                .thenThrow(new ResourceAccessException("timeout"))
                .thenReturn(List.of())
                .thenReturn(List.of(item("TMP", "-3")));

        assertThat(processor.process(TARGET).forecasts()).hasSize(1);
        verify(apiCaller, times(3)).call(any());
    }

    private MountainForecastItem item(String category, String value) {
        return new MountainForecastItem(
                "20261215", "1100", category, FORECAST_DATE, LocalTime.MIDNIGHT, value, 60, 128, "37.65", "126.97", "835", "북한산(정상)"
        );
    }
}
