package org.example.todayup.worker.batch.forecast.mountain.writer;

import java.sql.Types;
import java.util.Collection;
import java.util.List;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastBatchItem;
import org.example.todayup.worker.batch.forecast.mountain.dto.MountainForecastRow;
import org.example.todayup.worker.batch.forecast.mountain.dto.SunTimeRow;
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
public class MountainForecastWriter implements ItemWriter<MountainForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(MountainForecastWriter.class);

    private static final String DELETE_EXISTING_MOUNTAIN_FORECAST = """
            DELETE FROM forecast
            WHERE type = 'MOUNTAIN'
              AND grid_id IN (:gridIds)
              AND date_time IN (:dateTimes)
            """;

    private static final String INSERT_MOUNTAIN_FORECAST = """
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
                'MOUNTAIN',
                :precipitationProbability,
                :snowAccumulation,
                :gridId
            )
            """;

    private static final String DELETE_EXISTING_SUN_TIME = """
            DELETE FROM sun_time
            WHERE mountain_id IN (:mountainIds)
              AND date IN (:dates)
            """;

    private static final String INSERT_SUN_TIME = """
            INSERT INTO sun_time (
                sunrise,
                sunset,
                date,
                mountain_id
            ) VALUES (
                :sunrise,
                :sunset,
                :date,
                :mountainId
            )
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public MountainForecastWriter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void write(Chunk<? extends MountainForecastBatchItem> chunk) {
        List<MountainForecastRow> forecasts = chunk.getItems().stream()
                .map(MountainForecastBatchItem::forecasts)
                .flatMap(Collection::stream)
                .toList();
        saveForecasts(forecasts);

        List<SunTimeRow> sunTimes = chunk.getItems().stream()
                .map(MountainForecastBatchItem::sunTimes)
                .flatMap(Collection::stream)
                .toList();
        saveSunTimes(sunTimes);
    }

    private void saveForecasts(List<MountainForecastRow> forecasts) {
        if (forecasts.isEmpty()) {
            return;
        }

        List<Integer> gridIds = forecasts.stream()
                .map(MountainForecastRow::gridId)
                .distinct()
                .toList();
        List<java.time.LocalDateTime> dateTimes = forecasts.stream()
                .map(MountainForecastRow::dateTime)
                .distinct()
                .toList();

        jdbcTemplate.update(
                DELETE_EXISTING_MOUNTAIN_FORECAST,
                new MapSqlParameterSource()
                        .addValue("gridIds", gridIds)
                        .addValue("dateTimes", dateTimes)
        );
        jdbcTemplate.batchUpdate(INSERT_MOUNTAIN_FORECAST, toForecastSqlParameterSource(forecasts));
        log.info("Saved {} MOUNTAIN forecast row(s) into forecast table.", forecasts.size());
    }

    private void saveSunTimes(List<SunTimeRow> sunTimes) {
        if (sunTimes.isEmpty()) {
            return;
        }

        List<Long> mountainIds = sunTimes.stream()
                .map(SunTimeRow::mountainId)
                .distinct()
                .toList();
        List<java.time.LocalDate> dates = sunTimes.stream()
                .map(SunTimeRow::date)
                .distinct()
                .toList();

        jdbcTemplate.update(
                DELETE_EXISTING_SUN_TIME,
                new MapSqlParameterSource()
                        .addValue("mountainIds", mountainIds)
                        .addValue("dates", dates)
        );
        jdbcTemplate.batchUpdate(INSERT_SUN_TIME, toSunTimeSqlParameterSource(sunTimes));
        log.info("Saved {} sun time row(s).", sunTimes.size());
    }

    private MapSqlParameterSource[] toForecastSqlParameterSource(List<MountainForecastRow> forecasts) {
        return forecasts.stream()
                .map(this::createForecastParameterSource)
                .toArray(MapSqlParameterSource[]::new);
    }

    private MapSqlParameterSource createForecastParameterSource(MountainForecastRow forecast) {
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

    private MapSqlParameterSource[] toSunTimeSqlParameterSource(List<SunTimeRow> sunTimes) {
        return sunTimes.stream()
                .map(this::createSunTimeParameterSource)
                .toArray(MapSqlParameterSource[]::new);
    }

    private MapSqlParameterSource createSunTimeParameterSource(SunTimeRow sunTime) {
        return new MapSqlParameterSource()
                .addValue("mountainId", sunTime.mountainId())
                .addValue("date", sunTime.date())
                .addValue("sunrise", sunTime.sunrise())
                .addValue("sunset", sunTime.sunset(), Types.TIME);
    }
}
