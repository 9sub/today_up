package org.example.todayup.worker.batch.forecast.ultrashort.processor;


import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.support.ForecastApiTime;
import org.example.todayup.worker.batch.forecast.support.ForecastApiTimeUtil;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastRow;
import org.example.todayup.worker.batch.forecast.ultrashort.mapper.ForecastValueMapper;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.ultrashort.UltraShortForecastApiCaller;
import org.example.todayup.worker.kma.ultrashort.dto.request.UltraShortForecastApiRequest;
import org.example.todayup.worker.kma.ultrashort.dto.response.UltraShortForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
@StepScope
public class UltraShortForecastProcessor implements ItemProcessor<ForecastGrid, UltraShortForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(UltraShortForecastProcessor.class);

    private final UltraShortForecastApiCaller ultraShortForecastApiCaller;
    private final KmaApiProperties kmaApiProperties;
    private final ForecastValueMapper forecastValueMapper;

    public UltraShortForecastProcessor(
            UltraShortForecastApiCaller ultraShortForecastApiCaller,
            KmaApiProperties kmaApiProperties,
            ForecastValueMapper forecastValueMapper
    ){
        this.ultraShortForecastApiCaller = ultraShortForecastApiCaller;
        this.kmaApiProperties = kmaApiProperties;
        this.forecastValueMapper = forecastValueMapper;
    }

    @Override
    public UltraShortForecastBatchItem process(ForecastGrid grid){
        if(kmaApiProperties.key() == null || kmaApiProperties.key().isBlank()){
            log.warn("Skip KMA ultra short forecast call because kma.api.key is blank. gridId={}", grid.id());
            return UltraShortForecastBatchItem.empty(grid);
        }

        ForecastApiTime apiTime = ForecastApiTimeUtil.getUltraShortBaseTime(LocalDateTime.now());

        UltraShortForecastApiRequest request = new UltraShortForecastApiRequest(
                kmaApiProperties.key(),
                1,
                kmaApiProperties.ultraRows(),
                "JSON",
                apiTime.baseDate(),
                apiTime.baseTime(),
                grid.x(),
                grid.y()
        );

        List<UltraShortForecastItem> items;
        try {
            items = ultraShortForecastApiCaller.call(request);
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn(
                    "Skip KMA ultra short forecast because request failed. gridId={}, baseDate={}, baseTime={}, reason={}",
                    grid.id(),
                    apiTime.baseDate(),
                    apiTime.baseTime(),
                    exception.getMessage()
            );
            return UltraShortForecastBatchItem.empty(grid);
        }

        List<UltraShortForecastRow> forecasts = mapToForecastRows(grid.id(), items);

        log.info(
                "KMA ultra short forecast processed. gridId={}, baseDate={}, baseTime={}, forecastCount={}",
                grid.id(),
                apiTime.baseDate(),
                apiTime.baseTime(),
                forecasts.size()
        );

        return new UltraShortForecastBatchItem(grid, forecasts);
    }


    private List<UltraShortForecastRow> mapToForecastRows(int gridId, List<UltraShortForecastItem> items) {
        if(items == null || items.isEmpty()){
            return List.of();
        }

        Map<LocalDateTime, List<UltraShortForecastItem>> groupedByDateTime = items.stream()
                .filter(item -> item.forecastDate() != null)
                .filter(item -> item.forecastTime() != null)
                .collect(Collectors.groupingBy(
                        item -> LocalDateTime.of(item.forecastDate(), item.forecastTime())
                ));

        return groupedByDateTime.entrySet().stream()
                .map(entry -> mapForecastRow(gridId, entry.getKey(), entry.getValue()))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(UltraShortForecastRow::dateTime))
                .toList();

    }


    private UltraShortForecastRow mapForecastRow(
            int gridId,
            LocalDateTime forecastDateTime,
            List<UltraShortForecastItem> items
    ){
        Map<String, String> values = toCategoryValueMap(items);

        if(!values.containsKey("T1H")){
            return null;
        }

        String precipitation = values.getOrDefault("RN1", "강수없음");

        if(precipitation == null || precipitation.isBlank() || "0".equals(precipitation.trim())){
            precipitation = "강수없음";
        }

        return new UltraShortForecastRow(
                gridId,
                forecastDateTime,
                ForecastType.ULTRA_SHORT,
                forecastValueMapper.parseDouble(values.get("T1H"), 0.0),
                precipitation,
                forecastValueMapper.mapSky(values.getOrDefault("SKY", "4")),
                forecastValueMapper.parseDouble(values.get("REH"), 0.0),
                forecastValueMapper.mapPrecipitationType(values.getOrDefault("PTY", "0")),
                forecastValueMapper.mapWindDirection(values.getOrDefault("VEC", "0")),
                forecastValueMapper.parseDouble(values.get("WSD"), 0.0),
                0.0,
                "적설없음"
        );
    }

    private Map<String, String> toCategoryValueMap(List<UltraShortForecastItem> items) {
        return items.stream()
                .collect(Collectors.toMap(
                        UltraShortForecastItem::category,
                        item -> item.forecastValue() == null ? "" : item.forecastValue().trim(),
                        (first, second) -> first
                ));
    }


}
