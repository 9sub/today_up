package org.example.todayup.worker.batch.forecast.ultrashort.writer;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.ultrashort.dto.UltraShortForecastRow;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class UltraShortForecastWriterTest {

    @Test
    void writeUpdatesExistingShortRowsAndInsertsMissingRows() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        UltraShortForecastWriter writer = new UltraShortForecastWriter(jdbcTemplate);
        when(jdbcTemplate.batchUpdate(any(String.class), any(MapSqlParameterSource[].class)))
                .thenReturn(new int[] {1})
                .thenReturn(new int[] {0});

        writer.write(Chunk.of(batchItem(row())));

        verify(jdbcTemplate, times(2)).batchUpdate(any(String.class), any(MapSqlParameterSource[].class));
    }

    @Test
    void writeDoesNotTouchDatabaseWhenThereAreNoRows() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        UltraShortForecastWriter writer = new UltraShortForecastWriter(jdbcTemplate);

        writer.write(Chunk.of(new UltraShortForecastBatchItem(new ForecastGrid(1, 60, 127), List.of())));

        verify(jdbcTemplate, never()).batchUpdate(any(String.class), any(MapSqlParameterSource[].class));
    }

    @Test
    void writePropagatesDatabaseErrorWhenUpdateFails() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        UltraShortForecastWriter writer = new UltraShortForecastWriter(jdbcTemplate);
        when(jdbcTemplate.batchUpdate(any(String.class), any(MapSqlParameterSource[].class)))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> writer.write(Chunk.of(batchItem(row()))))
                .isInstanceOf(DataAccessResourceFailureException.class)
                .hasMessageContaining("db down");
    }

    private UltraShortForecastBatchItem batchItem(UltraShortForecastRow row) {
        return new UltraShortForecastBatchItem(new ForecastGrid(1, 60, 127), List.of(row));
    }

    private UltraShortForecastRow row() {
        return new UltraShortForecastRow(
                1,
                LocalDateTime.of(2026, 6, 23, 11, 0),
                24.0,
                "강수없음",
                Sky.SUNNY,
                55.0,
                PrecipitationType.NONE,
                WindDirection.N,
                2.5
        );
    }
}
