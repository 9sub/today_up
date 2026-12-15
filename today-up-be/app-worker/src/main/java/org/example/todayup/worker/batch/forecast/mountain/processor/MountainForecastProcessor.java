package org.example.todayup.worker.batch.forecast.mountain.processor;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastBatchItem;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastRow;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastTarget;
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
        log.info(
                "KMA mountain forecast processed. mountainId={}, baseDate={}, baseTime={}, forecastCount={}",
                target.mountainId(),
                apiTime.baseDate(),
                apiTime.baseTime(),
                forecasts.size()
        );
        return new MountainForecastBatchItem(target, forecasts);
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

    // 일출(SRE)과 일몰(SSE)도 함께 오지만 일몰이 틀려서 쓰지 않는다. 화면의 일출·일몰은 SunTime이 계산한다.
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

    private Map<String, String> toCategoryValueMap(List<MountainForecastItem> items) {
        return items.stream()
                .collect(Collectors.toMap(
                        MountainForecastItem::category,
                        item -> item.forecastValue() == null ? "" : item.forecastValue().trim(),
                        (first, second) -> first
                ));
    }

    private String normalizeEmptyAmount(String value, String emptyText) {
        if (value == null || value.isBlank() || "0".equals(value.trim()) || "0.0".equals(value.trim())) {
            return emptyText;
        }
        return value.trim();
    }
}
