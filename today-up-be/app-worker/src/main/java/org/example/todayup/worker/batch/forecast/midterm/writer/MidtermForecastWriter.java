package org.example.todayup.worker.batch.forecast.midterm.writer;

import java.util.Collection;
import java.util.List;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastBatchItem;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastRow;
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
public class MidtermForecastWriter implements ItemWriter<MidtermForecastBatchItem> {

    private static final Logger log = LoggerFactory.getLogger(MidtermForecastWriter.class);

    private static final String DELETE_EXISTING_MIDTERM_FORECAST = """
            DELETE FROM midterm_forecast
            WHERE land_reg_id IN (:landRegIds)
              AND tm_fc IN (:tmFcs)
            """;

    private static final String INSERT_MIDTERM_FORECAST = """
            INSERT INTO midterm_forecast (
                land_reg_id,
                temperature_reg_id,
                region_name,
                tm_fc,
                forecast_date,
                period,
                forecast_text,
                precipitation_probability,
                min_temperature,
                max_temperature
            ) VALUES (
                :landRegId,
                :temperatureRegId,
                :regionName,
                :tmFc,
                :forecastDate,
                :period,
                :forecastText,
                :precipitationProbability,
                :minTemperature,
                :maxTemperature
            )
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public MidtermForecastWriter(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void write(Chunk<? extends MidtermForecastBatchItem> chunk) {
        List<MidtermForecastRow> forecasts = chunk.getItems().stream()
                .map(MidtermForecastBatchItem::forecasts)
                .flatMap(Collection::stream)
                .toList();

        if (forecasts.isEmpty()) {
            log.info("No midterm forecast rows to insert for {} target(s).", chunk.size());
            return;
        }

        List<String> landRegIds = forecasts.stream()
                .map(MidtermForecastRow::landRegId)
                .distinct()
                .toList();
        List<String> tmFcs = forecasts.stream()
                .map(MidtermForecastRow::tmFc)
                .distinct()
                .toList();

        jdbcTemplate.update(
                DELETE_EXISTING_MIDTERM_FORECAST,
                new MapSqlParameterSource()
                        .addValue("landRegIds", landRegIds)
                        .addValue("tmFcs", tmFcs)
        );
        jdbcTemplate.batchUpdate(INSERT_MIDTERM_FORECAST, toSqlParameterSource(forecasts));
        log.info("Saved {} midterm forecast row(s) into midterm_forecast table.", forecasts.size());
    }

    private MapSqlParameterSource[] toSqlParameterSource(List<MidtermForecastRow> forecasts) {
        return forecasts.stream()
                .map(this::createParameterSource)
                .toArray(MapSqlParameterSource[]::new);
    }

    private MapSqlParameterSource createParameterSource(MidtermForecastRow forecast) {
        return new MapSqlParameterSource()
                .addValue("landRegId", forecast.landRegId())
                .addValue("temperatureRegId", forecast.temperatureRegId())
                .addValue("regionName", forecast.regionName())
                .addValue("tmFc", forecast.tmFc())
                .addValue("forecastDate", forecast.forecastDate())
                .addValue("period", forecast.period())
                .addValue("forecastText", forecast.forecastText())
                .addValue("precipitationProbability", forecast.precipitationProbability())
                .addValue("minTemperature", forecast.minTemperature())
                .addValue("maxTemperature", forecast.maxTemperature());
    }
}
