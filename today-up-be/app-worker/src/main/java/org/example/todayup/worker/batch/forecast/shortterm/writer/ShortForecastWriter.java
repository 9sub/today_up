package org.example.todayup.worker.batch.forecast.shortterm.writer;

import java.util.Collection;
import java.util.List;
import org.example.todayup.worker.batch.forecast.shortterm.dto.DailyTemperatureRow;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastRow;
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
public class ShortForecastWriter implements ItemWriter<ShortForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(ShortForecastWriter.class);

    private static final String DELETE_EXISTING_SHORT_FORECAST = """
            DELETE FROM forecast
            WHERE type = 'SHORT'
              AND grid_id IN (:gridIds)
              AND date_time IN (:dateTimes)
            """;

    private static final String INSERT_SHORT_FORECAST = """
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
                :precipitationProbability,
                :snowAccumulation,
                :gridId
            )
            """;

    private static final String DELETE_EXISTING_DAILY_TEMPERATURE = """
            DELETE FROM daily_temperature
            WHERE grid_id IN (:gridIds)
              AND date IN (:dates)
            """;

    private static final String INSERT_DAILY_TEMPERATURE = """
            INSERT INTO daily_temperature (
                date,
                highest_temperature,
                lowest_temperature,
                grid_id
            ) VALUES (
                :date,
                :highestTemperature,
                :lowestTemperature,
                :gridId
            )
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public ShortForecastWriter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void write(Chunk<? extends ShortForecastBatchItem> chunk) {
        List<ShortForecastRow> forecasts = chunk.getItems().stream()
                .map(ShortForecastBatchItem::forecasts)
                .flatMap(Collection::stream)
                .toList();

        if (forecasts.isEmpty()) {
            log.info("No short forecast rows to insert for {} grid item(s).", chunk.size());
        } else {
            List<Integer> gridIds = forecasts.stream()
                    .map(ShortForecastRow::gridId)
                    .distinct()
                    .toList();
            List<java.time.LocalDateTime> dateTimes = forecasts.stream()
                    .map(ShortForecastRow::dateTime)
                    .distinct()
                    .toList();

            jdbcTemplate.update(
                    DELETE_EXISTING_SHORT_FORECAST,
                    new MapSqlParameterSource()
                            .addValue("gridIds", gridIds)
                            .addValue("dateTimes", dateTimes)
            );
            jdbcTemplate.batchUpdate(INSERT_SHORT_FORECAST, toSqlParameterSource(forecasts));
            log.info("Saved {} SHORT forecast row(s) into forecast table.", forecasts.size());
        }

        List<DailyTemperatureRow> dailyTemperatures = chunk.getItems().stream()
                .map(ShortForecastBatchItem::dailyTemperatures)
                .flatMap(Collection::stream)
                .toList();
        saveDailyTemperatures(dailyTemperatures);
    }

    private MapSqlParameterSource[] toSqlParameterSource(List<ShortForecastRow> forecasts) {
        return forecasts.stream()
                .map(this::createParameterSource)
                .toArray(MapSqlParameterSource[]::new);
    }

    private MapSqlParameterSource createParameterSource(ShortForecastRow forecast) {
        return new MapSqlParameterSource()
                .addValue("temperature", forecast.temperature())
                .addValue("precipitation", forecast.precipitation())
                .addValue("sky", forecast.sky().name())
                .addValue("humidity", forecast.humidity())
                .addValue("precipitationType", forecast.precipitationType().name())
                .addValue("windDir", forecast.windDir().name())
                .addValue("windSpeed", forecast.windSpeed())
                .addValue("dateTime", forecast.dateTime())
                .addValue("precipitationProbability", forecast.precipitationProbability())
                .addValue("snowAccumulation", forecast.snowAccumulation())
                .addValue("gridId", forecast.gridId());
    }

    private void saveDailyTemperatures(List<DailyTemperatureRow> dailyTemperatures) {
        if (dailyTemperatures.isEmpty()) {
            return;
        }

        List<Integer> gridIds = dailyTemperatures.stream()
                .map(DailyTemperatureRow::gridId)
                .distinct()
                .toList();
        List<java.time.LocalDate> dates = dailyTemperatures.stream()
                .map(DailyTemperatureRow::date)
                .distinct()
                .toList();

        jdbcTemplate.update(
                DELETE_EXISTING_DAILY_TEMPERATURE,
                new MapSqlParameterSource()
                        .addValue("gridIds", gridIds)
                        .addValue("dates", dates)
        );
        jdbcTemplate.batchUpdate(INSERT_DAILY_TEMPERATURE, toDailyTemperatureSqlParameterSource(dailyTemperatures));
        log.info("Saved {} daily temperature row(s).", dailyTemperatures.size());
    }

    private MapSqlParameterSource[] toDailyTemperatureSqlParameterSource(List<DailyTemperatureRow> dailyTemperatures) {
        return dailyTemperatures.stream()
                .map(this::createDailyTemperatureParameterSource)
                .toArray(MapSqlParameterSource[]::new);
    }

    private MapSqlParameterSource createDailyTemperatureParameterSource(DailyTemperatureRow dailyTemperature) {
        return new MapSqlParameterSource()
                .addValue("date", dailyTemperature.date())
                .addValue("highestTemperature", dailyTemperature.highestTemperature())
                .addValue("lowestTemperature", dailyTemperature.lowestTemperature())
                .addValue("gridId", dailyTemperature.gridId());
    }
}
