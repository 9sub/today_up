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

    private static final String UPDATE_SHORT_FORECAST_WITH_ULTRA_SHORT = """
            UPDATE forecast
            SET temperature = :temperature,
                precipitation = :precipitation,
                sky = :sky,
                humidity = :humidity,
                precipitation_type = :precipitationType,
                wind_dir = :windDir,
                wind_speed = :windSpeed
            WHERE type = 'SHORT'
              AND grid_id = :gridId
              AND date_time = :dateTime
            """;

    // 초단기예보에는 강수확률이 없다. 0으로 채우면 비가 안 온다는 뜻이 되므로 비워 둔다.
    private static final String INSERT_ULTRA_SHORT_AS_SHORT_FORECAST_IF_MISSING = """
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
            )
            SELECT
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
            WHERE NOT EXISTS (
                SELECT 1
                FROM forecast
                WHERE type = 'SHORT'
                  AND grid_id = :gridId
                  AND date_time = :dateTime
            )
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

        MapSqlParameterSource[] parameterSources = toSqlParameterSource(forecasts);
        int updatedCount = countAffectedRows(jdbcTemplate.batchUpdate(
                UPDATE_SHORT_FORECAST_WITH_ULTRA_SHORT,
                parameterSources
        ));
        int insertedCount = countAffectedRows(jdbcTemplate.batchUpdate(
                INSERT_ULTRA_SHORT_AS_SHORT_FORECAST_IF_MISSING,
                parameterSources
        ));
        log.info(
                "Applied ultra short forecast row(s) to forecast(type=SHORT). updated={}, inserted={}, skipped={}",
                updatedCount,
                insertedCount,
                forecasts.size() - updatedCount - insertedCount
        );
    }

    private int countAffectedRows(int[] results) {
        int affectedCount = 0;
        for (int result : results) {
            if (result > 0) {
                affectedCount += result;
            }
        }
        return affectedCount;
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
