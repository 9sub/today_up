package org.example.todayup.worker.batch.forecast.mountain.processor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastBatchItem;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastRow;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastTarget;
import org.example.todayup.worker.batch.forecast.mountain.dto.SunTimeRow;
import org.example.todayup.worker.batch.forecast.support.ForecastApiTime;
import org.example.todayup.worker.batch.forecast.support.ForecastApiTimeUtil;
import org.example.todayup.worker.batch.forecast.ultrashort.mapper.ForecastValueMapper;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.mountain.MountainForecastApiCaller;
import org.example.todayup.worker.kma.mountain.dto.request.MountainForecastApiRequest;
import org.example.todayup.worker.kma.mountain.dto.response.MountainForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
@StepScope
public class MountainForecastProcessor implements ItemProcessor<MountainForecastTarget, MountainForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(MountainForecastProcessor.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final DateTimeFormatter SUN_TIME_FORMATTER = DateTimeFormatter.ofPattern("H:mm");

    private final MountainForecastApiCaller mountainForecastApiCaller;
    private final KmaApiProperties kmaApiProperties;
    private final ForecastValueMapper forecastValueMapper;

    public MountainForecastProcessor(
            MountainForecastApiCaller mountainForecastApiCaller,
            KmaApiProperties kmaApiProperties,
            ForecastValueMapper forecastValueMapper
    ) {
        this.mountainForecastApiCaller = mountainForecastApiCaller;
        this.kmaApiProperties = kmaApiProperties;
        this.forecastValueMapper = forecastValueMapper;
    }

    @Override
    public MountainForecastBatchItem process(MountainForecastTarget target) {
        String apiKey = kmaApiProperties.mountainKeyOrDefault();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Skip KMA mountain forecast call because kma.api.mountain-key is blank. mountainId={}", target.mountainId());
            return MountainForecastBatchItem.empty(target);
        }

        ForecastApiTime apiTime = ForecastApiTimeUtil.getShortBaseTime(LocalDateTime.now());
        MountainForecastApiRequest request = new MountainForecastApiRequest(
                apiKey,
                target.mountainCode(),
                apiTime.baseDate(),
                apiTime.baseTime()
        );

        List<MountainForecastItem> items = callWithRetry(target, request);
        if (items.isEmpty()) {
            return MountainForecastBatchItem.empty(target);
        }

        List<MountainForecastRow> forecasts = mapToForecastRows(target.gridId(), items);
        List<SunTimeRow> sunTimes = mapToSunTimes(target.mountainId(), items);
        log.info(
                "KMA mountain forecast processed. mountainId={}, baseDate={}, baseTime={}, forecastCount={}, sunTimeCount={}",
                target.mountainId(),
                apiTime.baseDate(),
                apiTime.baseTime(),
                forecasts.size(),
                sunTimes.size()
        );
        return new MountainForecastBatchItem(target, forecasts, sunTimes);
    }

    // 산악예보 API는 응답 없이 끊기는 경우가 잦아 몇 번 더 요청한다.
    private List<MountainForecastItem> callWithRetry(MountainForecastTarget target, MountainForecastApiRequest request) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                List<MountainForecastItem> items = mountainForecastApiCaller.call(request);
                if (items != null && !items.isEmpty()) {
                    return items;
                }
                log.warn("KMA mountain forecast returned no items. mountainId={}, attempt={}/{}",
                        target.mountainId(), attempt, MAX_ATTEMPTS);
            } catch (RestClientException | IllegalArgumentException exception) {
                log.warn("KMA mountain forecast request failed. mountainId={}, attempt={}/{}, reason={}",
                        target.mountainId(), attempt, MAX_ATTEMPTS, exception.getMessage());
            }
        }
        return List.of();
    }

    private List<MountainForecastRow> mapToForecastRows(int gridId, List<MountainForecastItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }

        Map<LocalDateTime, List<MountainForecastItem>> groupedByDateTime = items.stream()
                .filter(item -> item.forecastDate() != null)
                .filter(item -> item.forecastTime() != null)
                .filter(item -> !"SRE".equals(item.category()) && !"SSE".equals(item.category()))
                .collect(Collectors.groupingBy(item -> LocalDateTime.of(item.forecastDate(), item.forecastTime())));

        return groupedByDateTime.entrySet().stream()
                .map(entry -> mapForecastRow(gridId, entry.getKey(), entry.getValue()))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(MountainForecastRow::dateTime))
                .toList();
    }

    private MountainForecastRow mapForecastRow(
            int gridId,
            LocalDateTime forecastDateTime,
            List<MountainForecastItem> items
    ) {
        Map<String, String> values = toCategoryValueMap(items);

        if (!values.containsKey("TMP")) {
            return null;
        }

        String precipitation = normalizeEmptyAmount(values.getOrDefault("PCP", "강수없음"), "강수없음");
        String snowAccumulation = normalizeEmptyAmount(values.getOrDefault("SNO", "적설없음"), "적설없음");

        return new MountainForecastRow(
                gridId,
                forecastDateTime,
                forecastValueMapper.parseDouble(values.get("TMP"), 0.0),
                precipitation,
                forecastValueMapper.mapSky(values.getOrDefault("SKY", "4")),
                forecastValueMapper.parseDouble(values.get("REH"), 0.0),
                forecastValueMapper.derivePrecipitationType(precipitation, snowAccumulation),
                forecastValueMapper.mapWindDirection(values.getOrDefault("VEC", "0")),
                forecastValueMapper.parseDouble(values.get("WSD"), 0.0),
                forecastValueMapper.parseDouble(values.get("POP"), 0.0),
                snowAccumulation
        );
    }

    private List<SunTimeRow> mapToSunTimes(long mountainId, List<MountainForecastItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }

        Map<LocalDate, List<MountainForecastItem>> groupedByDate = items.stream()
                .filter(item -> item.forecastDate() != null)
                .filter(item -> "SRE".equals(item.category()) || "SSE".equals(item.category()))
                .collect(Collectors.groupingBy(MountainForecastItem::forecastDate));

        List<SunTimeRow> sunTimes = groupedByDate.entrySet().stream()
                .map(entry -> mapSunTime(mountainId, entry.getKey(), entry.getValue()))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(SunTimeRow::date))
                .toList();
        if (!hasCopiedSunsetMinutes(sunTimes)) {
            return sunTimes;
        }

        log.warn("Drop KMA sunset because its minutes are copied from sunrise. mountainId={}", mountainId);
        return sunTimes.stream()
                .map(SunTimeRow::withoutSunset)
                .toList();
    }

    // 기상청 응답의 일몰은 "분"이 일출의 "분"과 같은 채로 와서 실제보다 늦다(예: 07:40 / 17:40).
    // 여러 날이 모두 그러면 잘못된 값으로 보고 쓰지 않는다. 기상청이 고치면 자동으로 다시 쓰인다.
    private boolean hasCopiedSunsetMinutes(List<SunTimeRow> sunTimes) {
        return sunTimes.size() > 1 && sunTimes.stream()
                .allMatch(sunTime -> sunTime.sunset() != null
                        && sunTime.sunrise().getMinute() == sunTime.sunset().getMinute());
    }

    private SunTimeRow mapSunTime(
            long mountainId,
            LocalDate date,
            List<MountainForecastItem> items
    ) {
        Map<String, String> values = toCategoryValueMap(items);
        LocalTime sunrise = parseSunTime(values.get("SRE"));
        LocalTime sunset = parseSunTime(values.get("SSE"));
        if (sunrise == null) {
            return null;
        }
        return new SunTimeRow(mountainId, date, sunrise, sunset);
    }

    private Map<String, String> toCategoryValueMap(List<MountainForecastItem> items) {
        return items.stream()
                .collect(Collectors.toMap(
                        MountainForecastItem::category,
                        item -> item.forecastValue() == null ? "" : item.forecastValue().trim(),
                        (first, second) -> first
                ));
    }

    private LocalTime parseSunTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(value.trim(), SUN_TIME_FORMATTER);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private String normalizeEmptyAmount(String value, String emptyText) {
        if (value == null || value.isBlank() || "0".equals(value.trim()) || "0.0".equals(value.trim())) {
            return emptyText;
        }
        return value.trim();
    }
}
