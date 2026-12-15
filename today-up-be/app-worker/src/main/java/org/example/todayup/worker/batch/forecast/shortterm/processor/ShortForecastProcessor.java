package org.example.todayup.worker.batch.forecast.shortterm.processor;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.worker.batch.forecast.shortterm.dto.DailyTemperatureRow;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastRow;
import org.example.todayup.worker.batch.forecast.support.ForecastApiTime;
import org.example.todayup.worker.batch.forecast.support.ForecastApiTimeUtil;
import org.example.todayup.worker.batch.forecast.ultrashort.mapper.ForecastValueMapper;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.shortterm.ShortForecastApiCaller;
import org.example.todayup.worker.kma.shortterm.dto.request.ShortForecastApiRequest;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
@StepScope
public class ShortForecastProcessor implements ItemProcessor<ForecastGrid, ShortForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(ShortForecastProcessor.class);

    private final ShortForecastApiCaller shortForecastApiCaller;
    private final KmaApiProperties kmaApiProperties;
    private final ForecastValueMapper forecastValueMapper;

    public ShortForecastProcessor(
            ShortForecastApiCaller shortForecastApiCaller,
            KmaApiProperties kmaApiProperties,
            ForecastValueMapper forecastValueMapper
    ) {
        this.shortForecastApiCaller = shortForecastApiCaller;
        this.kmaApiProperties = kmaApiProperties;
        this.forecastValueMapper = forecastValueMapper;
    }

    @Override
    public ShortForecastBatchItem process(ForecastGrid grid) {
        String apiKey = kmaApiProperties.shortKeyOrDefault();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Skip KMA short forecast call because kma.api.key is blank. gridId={}", grid.id());
            return ShortForecastBatchItem.empty(grid);
        }

        ForecastApiTime apiTime = ForecastApiTimeUtil.getShortBaseTime(LocalDateTime.now());
        ShortForecastApiRequest request = new ShortForecastApiRequest(
                apiKey,
                1,
                kmaApiProperties.shortRows(),
                "JSON",
                apiTime.baseDate(),
                apiTime.baseTime(),
                grid.x(),
                grid.y()
        );

        List<ShortForecastItem> items;
        try {
            items = shortForecastApiCaller.call(request);
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn(
                    "Skip KMA short forecast because request failed. gridId={}, baseDate={}, baseTime={}, reason={}",
                    grid.id(),
                    apiTime.baseDate(),
                    apiTime.baseTime(),
                    exception.getMessage()
            );
            return ShortForecastBatchItem.empty(grid);
        }

        List<ShortForecastRow> forecasts = mapToRows(grid.id(), items);
        List<DailyTemperatureRow> dailyTemperatures = mapToDailyTemperatures(grid.id(), items);
        log.info(
                "KMA short forecast processed. gridId={}, baseDate={}, baseTime={}, forecastCount={}, dailyTemperatureCount={}",
                grid.id(),
                apiTime.baseDate(),
                apiTime.baseTime(),
                forecasts.size(),
                dailyTemperatures.size()
        );
        return new ShortForecastBatchItem(grid, forecasts, dailyTemperatures);
    }

    private List<ShortForecastRow> mapToRows(int gridId, List<ShortForecastItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }

        Map<LocalDateTime, List<ShortForecastItem>> groupedByDateTime = items.stream()
                .filter(item -> item.forecastDate() != null)
                .filter(item -> item.forecastTime() != null)
                .collect(Collectors.groupingBy(
                        item -> LocalDateTime.of(item.forecastDate(), item.forecastTime())
                ));

        return groupedByDateTime.entrySet().stream()
                .map(entry -> mapForecastRow(gridId, entry.getKey(), entry.getValue()))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(ShortForecastRow::dateTime))
                .toList();
    }

    private ShortForecastRow mapForecastRow(
            int gridId,
            LocalDateTime forecastDateTime,
            List<ShortForecastItem> items
    ) {
        Map<String, String> values = items.stream()
                .collect(Collectors.toMap(
                        ShortForecastItem::category,
                        item -> item.forecastValue() == null ? "" : item.forecastValue().trim(),
                        (first, second) -> first
                ));

        if (!values.containsKey("TMP")) {
            return null;
        }

        String precipitation = normalizeEmptyAmount(values.getOrDefault("PCP", "강수없음"), "강수없음");
        String snowAccumulation = normalizeEmptyAmount(values.getOrDefault("SNO", "적설없음"), "적설없음");

        return new ShortForecastRow(
                gridId,
                forecastDateTime,
                forecastValueMapper.parseDouble(values.get("TMP"), 0.0),
                precipitation,
                forecastValueMapper.mapSky(values.getOrDefault("SKY", "4")),
                forecastValueMapper.parseDouble(values.get("REH"), 0.0),
                mapPrecipitationType(values.get("PTY"), precipitation, snowAccumulation),
                forecastValueMapper.mapWindDirection(values.getOrDefault("VEC", "0")),
                forecastValueMapper.parseDouble(values.get("WSD"), 0.0),
                forecastValueMapper.parseDouble(values.get("POP"), 0.0),
                snowAccumulation
        );
    }

    // 비·눈 구분은 기상청이 준 값을 그대로 쓴다. 그 값이 빠져서 왔을 때만 강수량과 적설량으로 짐작한다.
    private PrecipitationType mapPrecipitationType(String code, String precipitation, String snowAccumulation) {
        if (code == null || code.isBlank()) {
            return forecastValueMapper.derivePrecipitationType(precipitation, snowAccumulation);
        }
        return forecastValueMapper.mapPrecipitationType(code);
    }

    private List<DailyTemperatureRow> mapToDailyTemperatures(int gridId, List<ShortForecastItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }

        Map<LocalDate, List<ShortForecastItem>> groupedByDate = items.stream()
                .filter(item -> item.forecastDate() != null)
                .filter(item -> "TMX".equals(item.category()) || "TMN".equals(item.category()))
                .collect(Collectors.groupingBy(ShortForecastItem::forecastDate));

        return groupedByDate.entrySet().stream()
                .map(entry -> mapDailyTemperature(gridId, entry.getKey(), entry.getValue()))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(DailyTemperatureRow::date))
                .toList();
    }

    private DailyTemperatureRow mapDailyTemperature(
            int gridId,
            LocalDate date,
            List<ShortForecastItem> items
    ) {
        Map<String, String> values = items.stream()
                .collect(Collectors.toMap(
                        ShortForecastItem::category,
                        item -> item.forecastValue() == null ? "" : item.forecastValue().trim(),
                        (first, second) -> first
                ));

        Double highestTemperature = forecastValueMapper.parseDoubleOrNull(values.get("TMX"));
        Double lowestTemperature = forecastValueMapper.parseDoubleOrNull(values.get("TMN"));
        if (highestTemperature == null && lowestTemperature == null) {
            return null;
        }

        return new DailyTemperatureRow(
                gridId,
                date,
                highestTemperature,
                lowestTemperature
        );
    }

    private String normalizeEmptyAmount(String value, String emptyText) {
        if (value == null || value.isBlank() || "0".equals(value.trim()) || "0.0".equals(value.trim())) {
            return emptyText;
        }
        return value.trim();
    }
}
