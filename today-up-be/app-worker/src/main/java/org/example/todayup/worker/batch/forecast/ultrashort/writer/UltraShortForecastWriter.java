package org.example.todayup.worker.batch.forecast.ultrashort.writer;

import java.util.Collection;
import java.util.List;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class UltraShortForecastWriter implements ItemWriter<UltraShortForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(UltraShortForecastWriter.class);

    // 이미 있는 단기예보는 초단기예보에 있는 값만 고친다. 강수확률과 적설은 초단기예보에 없어 그대로 둔다.
    // 단기예보가 없으면 새로 넣는다. 강수확률을 0으로 채우면 비가 안 온다는 뜻이 되므로 비워 둔다.
    private static final String UPSERT_ULTRA_SHORT_AS_SHORT_FORECAST = """
            INSERT INTO forecast (
                temperature,
                precipitation,
                sky,
                humidity,
                precipitation_type,
                wind_dir,
                wind_speed,
                date_time,
                type,
                precipitation_probability,
                snow_accumulation,
                grid_id
            ) VALUES (
                :temperature,
                :precipitation,
                :sky,
                :humidity,
                :precipitationType,
                :windDir,
                :windSpeed,
                :dateTime,
                'SHORT',
                NULL,
                '적설없음',
                :gridId
            ) AS new
            ON DUPLICATE KEY UPDATE
                temperature = new.temperature,
                precipitation = new.precipitation,
                sky = new.sky,
                humidity = new.humidity,
                precipitation_type = new.precipitation_type,
                wind_dir = new.wind_dir,
                wind_speed = new.wind_speed
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public UltraShortForecastWriter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void write(Chunk<? extends UltraShortForecastBatchItem> chunk) {
        List<? extends UltraShortForecastBatchItem> items = chunk.getItems();
        List<UltraShortForecastRow> forecasts = items.stream()
                .map(UltraShortForecastBatchItem::forecasts)
                .flatMap(Collection::stream)
                .toList();

        if (forecasts.isEmpty()) {
            log.info("No ultra short forecast rows to apply for {} grid item(s).", items.size());
            return;
        }

        jdbcTemplate.batchUpdate(UPSERT_ULTRA_SHORT_AS_SHORT_FORECAST, toSqlParameterSource(forecasts));
        log.info("Applied {} ultra short forecast row(s) to forecast(type=SHORT).", forecasts.size());
    }

    private MapSqlParameterSource[] toSqlParameterSource(List<UltraShortForecastRow> forecasts) {
        return forecasts.stream()
                .map(this::createParameterSource)
                .toArray(MapSqlParameterSource[]::new);
    }

    private MapSqlParameterSource createParameterSource(UltraShortForecastRow forecast) {
        return new MapSqlParameterSource()
                .addValue("temperature", forecast.temperature())
                .addValue("precipitation", forecast.precipitation())
                .addValue("sky", forecast.sky().name())
                .addValue("humidity", forecast.humidity())
                .addValue("precipitationType", forecast.precipitationType().name())
                .addValue("windDir", forecast.windDir().name())
                .addValue("windSpeed", forecast.windSpeed())
                .addValue("dateTime", forecast.dateTime())
                .addValue("gridId", forecast.gridId());
    }
}
