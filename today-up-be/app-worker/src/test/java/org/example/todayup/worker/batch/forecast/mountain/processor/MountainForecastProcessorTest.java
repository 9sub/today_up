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
import org.example.todayup.worker.batch.forecast.mountain.dto.SunTimeRow;
import org.example.todayup.worker.batch.forecast.ultrashort.mapper.ForecastValueMapper;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.mountain.MountainForecastApiCaller;
import org.example.todayup.worker.kma.mountain.dto.response.MountainForecastItem;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class MountainForecastProcessorTest {

    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate SECOND_DAY = FIRST_DAY.plusDays(1);
    private static final MountainForecastTarget TARGET = new MountainForecastTarget(6L, 40, 1);

    private final MountainForecastApiCaller apiCaller = mock(MountainForecastApiCaller.class);
    private final MountainForecastProcessor processor = new MountainForecastProcessor(
            apiCaller,
            new KmaApiProperties(null, "test-key", null, null, null, null, null, 0, 0),
            new ForecastValueMapper()
    );

    @Test
    void dropsSunsetWhenItsMinutesAreCopiedFromSunriseEveryDay() {
        when(apiCaller.call(any())).thenReturn(List.of(
                item("SRE", FIRST_DAY, " 07:40"), item("SSE", FIRST_DAY, " 17:40"),
                item("SRE", SECOND_DAY, " 07:41"), item("SSE", SECOND_DAY, " 17:41")
        ));

        assertThat(processor.process(TARGET).sunTimes()).containsExactly(
                new SunTimeRow(6L, FIRST_DAY, LocalTime.of(7, 40), null),
                new SunTimeRow(6L, SECOND_DAY, LocalTime.of(7, 41), null)
        );
    }

    @Test
    void keepsSunsetWhenItIsCorrect() {
        when(apiCaller.call(any())).thenReturn(List.of(
                item("SRE", FIRST_DAY, " 07:40"), item("SSE", FIRST_DAY, " 17:15"),
                item("SRE", SECOND_DAY, " 07:41"), item("SSE", SECOND_DAY, " 17:15")
        ));

        assertThat(processor.process(TARGET).sunTimes()).containsExactly(
                new SunTimeRow(6L, FIRST_DAY, LocalTime.of(7, 40), LocalTime.of(17, 15)),
                new SunTimeRow(6L, SECOND_DAY, LocalTime.of(7, 41), LocalTime.of(17, 15))
        );
    }

    @Test
    void retriesWhenRequestFails() {
        when(apiCaller.call(any()))
                .thenThrow(new ResourceAccessException("timeout"))
                .thenReturn(List.of())
                .thenReturn(List.of(item("SRE", FIRST_DAY, " 07:40"), item("SSE", FIRST_DAY, " 17:15")));

        assertThat(processor.process(TARGET).sunTimes()).hasSize(1);
        verify(apiCaller, times(3)).call(any());
    }

    private MountainForecastItem item(String category, LocalDate date, String value) {
        return new MountainForecastItem(
                "20261215", "1100", category, date, LocalTime.MIDNIGHT, value, 60, 128, "37.65", "126.97", "835", "북한산(정상)"
        );
    }
}
