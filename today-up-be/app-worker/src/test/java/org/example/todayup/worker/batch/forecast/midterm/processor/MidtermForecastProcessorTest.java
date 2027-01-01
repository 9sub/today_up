package org.example.todayup.worker.batch.forecast.midterm.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastRow;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastTarget;
import org.example.todayup.worker.batch.forecast.midterm.reader.MidtermForecastReader;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.midterm.MidtermLandForecastApiCaller;
import org.example.todayup.worker.kma.midterm.MidtermTemperatureForecastApiCaller;
import org.example.todayup.worker.kma.midterm.dto.request.MidtermForecastApiRequest;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermLandForecastItem;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MidtermForecastProcessorTest {

    private static final MidtermForecastTarget TARGET = new MidtermForecastTarget("11C10000", "11C10301", "충북");

    private final MidtermLandForecastApiCaller landApiCaller = mock(MidtermLandForecastApiCaller.class);
    private final MidtermTemperatureForecastApiCaller temperatureApiCaller = mock(MidtermTemperatureForecastApiCaller.class);
    private final KmaApiProperties properties = new KmaApiProperties(null, "test-key", null, null, null, null, null, 0, 0);
    private final MidtermForecastProcessor processor =
            new MidtermForecastProcessor(landApiCaller, temperatureApiCaller, properties);

    @Test
    void usesPreviousEveningIssueWhenLatestIssueHasNoData() throws Exception {
        when(landApiCaller.call(any()))
                .thenReturn(List.of())
                .thenReturn(List.of(new ObjectMapper().readValue(
                        "{\"regId\":\"11C10000\",\"wf5Am\":\"맑음\",\"rnSt5Am\":10}", MidtermLandForecastItem.class)));

        List<MidtermForecastRow> forecasts = processor.process(TARGET).forecasts();

        ArgumentCaptor<MidtermForecastApiRequest> requests = ArgumentCaptor.forClass(MidtermForecastApiRequest.class);
        verify(landApiCaller, times(2)).call(requests.capture());
        String latest = requests.getAllValues().getFirst().tmFc();
        String previous = requests.getAllValues().getLast().tmFc();
        assertThat(previous).endsWith("1800").isLessThan(latest);
        assertThat(forecasts).singleElement().satisfies(forecast -> {
            assertThat(forecast.tmFc()).isEqualTo(previous);
            assertThat(forecast.forecastText()).isEqualTo("맑음");
        });
    }

    @Test
    void savesNothingWhenBothIssuesHaveNoData() {
        when(landApiCaller.call(any())).thenReturn(List.of());

        assertThat(processor.process(TARGET).forecasts()).isEmpty();
        verifyNoInteractions(temperatureApiCaller);
    }

    @Test
    void findsLatestIssueOneHourAfterAnnouncement() {
        LocalDateTime midnight = LocalDateTime.of(2027, 1, 2, 0, 0);

        assertThat(MidtermForecastProcessor.latestIssuedAt(midnight.withHour(2))).isEqualTo(midnight.minusHours(6));
        assertThat(MidtermForecastProcessor.latestIssuedAt(midnight.withHour(8))).isEqualTo(midnight.withHour(6));
        assertThat(MidtermForecastProcessor.latestIssuedAt(midnight.withHour(18))).isEqualTo(midnight.withHour(6));
        assertThat(MidtermForecastProcessor.latestIssuedAt(midnight.withHour(20))).isEqualTo(midnight.withHour(18));
    }

    @Test
    void readsAllTenRegionsByDefault() {
        MidtermForecastReader reader = new MidtermForecastReader(properties);

        int count = 0;
        while (reader.read() != null) {
            count++;
        }

        assertThat(count).isEqualTo(10);
    }
}
