package org.example.todayup.worker.batch.forecast.midterm.processor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastBatchItem;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastRow;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastTarget;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.midterm.MidtermLandForecastApiCaller;
import org.example.todayup.worker.kma.midterm.MidtermTemperatureForecastApiCaller;
import org.example.todayup.worker.kma.midterm.dto.request.MidtermForecastApiRequest;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermLandForecastItem;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermTemperatureForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
@StepScope
public class MidtermForecastProcessor implements ItemProcessor<MidtermForecastTarget, MidtermForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(MidtermForecastProcessor.class);
    private static final DateTimeFormatter TM_FC_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    private final MidtermLandForecastApiCaller landForecastApiCaller;
    private final MidtermTemperatureForecastApiCaller temperatureForecastApiCaller;
    private final KmaApiProperties kmaApiProperties;

    public MidtermForecastProcessor(
            MidtermLandForecastApiCaller landForecastApiCaller,
            MidtermTemperatureForecastApiCaller temperatureForecastApiCaller,
            KmaApiProperties kmaApiProperties
    ) {
        this.landForecastApiCaller = landForecastApiCaller;
        this.temperatureForecastApiCaller = temperatureForecastApiCaller;
        this.kmaApiProperties = kmaApiProperties;
    }

    @Override
    public MidtermForecastBatchItem process(MidtermForecastTarget target) {
        String apiKey = kmaApiProperties.midtermKeyOrDefault();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Skip KMA midterm forecast call because kma.api.midterm-key is blank. landRegId={}", target.landRegId());
            return MidtermForecastBatchItem.empty(target);
        }

        LocalDateTime issuedAt = latestIssuedAt(LocalDateTime.now());
        List<MidtermLandForecastItem> landItems;
        List<MidtermTemperatureForecastItem> temperatureItems;
        try {
            landItems = landForecastApiCaller.call(request(apiKey, target.landRegId(), issuedAt));
            if (landItems.isEmpty()) {
                // 06시 발표는 자료 없음으로 오기도 한다. 그때는 바로 앞 18시 발표를 쓴다.
                issuedAt = issuedAt.toLocalDate().minusDays(1).atTime(18, 0);
                landItems = landForecastApiCaller.call(request(apiKey, target.landRegId(), issuedAt));
            }
            if (landItems.isEmpty()) {
                log.warn("KMA midterm land forecast returned no item. landRegId={}, issuedAt={}", target.landRegId(), issuedAt);
                return MidtermForecastBatchItem.empty(target);
            }
            temperatureItems = temperatureForecastApiCaller.call(request(apiKey, target.temperatureRegId(), issuedAt));
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn(
                    "Skip KMA midterm forecast because request failed. landRegId={}, temperatureRegId={}, issuedAt={}, reason={}",
                    target.landRegId(),
                    target.temperatureRegId(),
                    issuedAt,
                    exception.getMessage()
            );
            return MidtermForecastBatchItem.empty(target);
        }

        String tmFc = issuedAt.format(TM_FC_FORMATTER);
        MidtermLandForecastItem land = landItems.getFirst();
        MidtermTemperatureForecastItem temperature = temperatureItems.isEmpty() ? null : temperatureItems.getFirst();
        List<MidtermForecastRow> rows = mapRows(target, tmFc, land, temperature);

        log.info(
                "KMA midterm forecast processed. landRegId={}, temperatureRegId={}, tmFc={}, forecastCount={}",
                target.landRegId(),
                target.temperatureRegId(),
                tmFc,
                rows.size()
        );
        return new MidtermForecastBatchItem(target, rows);
    }

    private MidtermForecastApiRequest request(String apiKey, String regionId, LocalDateTime issuedAt) {
        return new MidtermForecastApiRequest(apiKey, 1, 10, "JSON", regionId, issuedAt.format(TM_FC_FORMATTER));
    }

    static LocalDateTime latestIssuedAt(LocalDateTime now) {
        LocalDateTime available = now.minusHours(1);
        LocalDate date = available.toLocalDate();
        LocalTime time = available.toLocalTime();

        if (time.isBefore(LocalTime.of(6, 0))) {
            return date.minusDays(1).atTime(18, 0);
        }
        return date.atTime(time.isBefore(LocalTime.of(18, 0)) ? 6 : 18, 0);
    }

    private List<MidtermForecastRow> mapRows(
            MidtermForecastTarget target,
            String tmFc,
            MidtermLandForecastItem land,
            MidtermTemperatureForecastItem temperature
    ) {
        LocalDate baseDate = LocalDate.parse(tmFc.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
        List<MidtermForecastRow> rows = new ArrayList<>();

        rows.add(row(target, tmFc, baseDate.plusDays(3), "AM", land.wf3Am(), land.rnSt3Am(), min(temperature, 3), max(temperature, 3)));
        rows.add(row(target, tmFc, baseDate.plusDays(3), "PM", land.wf3Pm(), land.rnSt3Pm(), min(temperature, 3), max(temperature, 3)));
        rows.add(row(target, tmFc, baseDate.plusDays(4), "AM", land.wf4Am(), land.rnSt4Am(), min(temperature, 4), max(temperature, 4)));
        rows.add(row(target, tmFc, baseDate.plusDays(4), "PM", land.wf4Pm(), land.rnSt4Pm(), min(temperature, 4), max(temperature, 4)));
        rows.add(row(target, tmFc, baseDate.plusDays(5), "AM", land.wf5Am(), land.rnSt5Am(), min(temperature, 5), max(temperature, 5)));
        rows.add(row(target, tmFc, baseDate.plusDays(5), "PM", land.wf5Pm(), land.rnSt5Pm(), min(temperature, 5), max(temperature, 5)));
        rows.add(row(target, tmFc, baseDate.plusDays(6), "AM", land.wf6Am(), land.rnSt6Am(), min(temperature, 6), max(temperature, 6)));
        rows.add(row(target, tmFc, baseDate.plusDays(6), "PM", land.wf6Pm(), land.rnSt6Pm(), min(temperature, 6), max(temperature, 6)));
        rows.add(row(target, tmFc, baseDate.plusDays(7), "AM", land.wf7Am(), land.rnSt7Am(), min(temperature, 7), max(temperature, 7)));
        rows.add(row(target, tmFc, baseDate.plusDays(7), "PM", land.wf7Pm(), land.rnSt7Pm(), min(temperature, 7), max(temperature, 7)));
        rows.add(row(target, tmFc, baseDate.plusDays(8), "DAY", land.wf8(), land.rnSt8(), min(temperature, 8), max(temperature, 8)));
        rows.add(row(target, tmFc, baseDate.plusDays(9), "DAY", land.wf9(), land.rnSt9(), min(temperature, 9), max(temperature, 9)));
        rows.add(row(target, tmFc, baseDate.plusDays(10), "DAY", land.wf10(), land.rnSt10(), min(temperature, 10), max(temperature, 10)));

        return rows.stream()
                .filter(row -> row.forecastText() != null && !row.forecastText().isBlank())
                .toList();
    }

    private MidtermForecastRow row(
            MidtermForecastTarget target,
            String tmFc,
            LocalDate forecastDate,
            String period,
            String forecastText,
            Integer precipitationProbability,
            Double minTemperature,
            Double maxTemperature
    ) {
        return new MidtermForecastRow(
                target.landRegId(),
                target.temperatureRegId(),
                target.regionName(),
                tmFc,
                forecastDate,
                period,
                forecastText,
                precipitationProbability,
                minTemperature,
                maxTemperature
        );
    }

    private Double min(MidtermTemperatureForecastItem item, int day) {
        if (item == null) {
            return null;
        }
        return switch (day) {
            case 3 -> item.taMin3();
            case 4 -> item.taMin4();
            case 5 -> item.taMin5();
            case 6 -> item.taMin6();
            case 7 -> item.taMin7();
            case 8 -> item.taMin8();
            case 9 -> item.taMin9();
            case 10 -> item.taMin10();
            default -> null;
        };
    }

    private Double max(MidtermTemperatureForecastItem item, int day) {
        if (item == null) {
            return null;
        }
        return switch (day) {
            case 3 -> item.taMax3();
            case 4 -> item.taMax4();
            case 5 -> item.taMax5();
            case 6 -> item.taMax6();
            case 7 -> item.taMax7();
            case 8 -> item.taMax8();
            case 9 -> item.taMax9();
            case 10 -> item.taMax10();
            default -> null;
        };
    }
}
