package org.example.todayup.worker.batch.forecast.shortterm.writer;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastRow;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class ShortForecastWriterTest {

    @Test
    void writeDeletesExistingRowsAndBatchInsertsForecastRows() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        ShortForecastWriter writer = new ShortForecastWriter(jdbcTemplate);

        writer.write(Chunk.of(batchItem(row())));

        verify(jdbcTemplate).update(any(String.class), any(MapSqlParameterSource.class));
        verify(jdbcTemplate).batchUpdate(any(String.class), any(MapSqlParameterSource[].class));
    }

    @Test
    void writeDoesNotTouchDatabaseWhenThereAreNoRows() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        ShortForecastWriter writer = new ShortForecastWriter(jdbcTemplate);

        writer.write(Chunk.of(new ShortForecastBatchItem(new ForecastGrid(1, 60, 127), List.of())));

        verify(jdbcTemplate, never()).update(any(String.class), any(MapSqlParameterSource.class));
        verify(jdbcTemplate, never()).batchUpdate(any(String.class), any(MapSqlParameterSource[].class));
    }

    @Test
    void writePropagatesDatabaseErrorWhenInsertFails() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        ShortForecastWriter writer = new ShortForecastWriter(jdbcTemplate);
        when(jdbcTemplate.batchUpdate(any(String.class), any(MapSqlParameterSource[].class)))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> writer.write(Chunk.of(batchItem(row()))))
                .isInstanceOf(DataAccessResourceFailureException.class)
                .hasMessageContaining("db down");

        verify(jdbcTemplate).update(any(String.class), any(MapSqlParameterSource.class));
        verify(jdbcTemplate).batchUpdate(any(String.class), any(MapSqlParameterSource[].class));
    }

    private ShortForecastBatchItem batchItem(ShortForecastRow row) {
        return new ShortForecastBatchItem(new ForecastGrid(1, 60, 127), List.of(row));
    }

    private ShortForecastRow row() {
        return new ShortForecastRow(
                1,
                LocalDateTime.of(2026, 6, 22, 15, 0),
                24.0,
                "강수없음",
                Sky.SUNNY,
                55.0,
                PrecipitationType.NONE,
                WindDirection.N,
                2.5,
                10.0,
                "적설없음"
        );
    }
}
