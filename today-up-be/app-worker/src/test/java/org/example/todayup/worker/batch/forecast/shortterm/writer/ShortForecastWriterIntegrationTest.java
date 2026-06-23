package org.example.todayup.worker.batch.forecast.shortterm.writer;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ForecastGrid;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastBatchItem;
import org.example.todayup.worker.batch.forecast.shortterm.dto.ShortForecastRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ShortForecastWriterIntegrationTest {

    @Autowired
    private NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUpSchema() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS grid (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    x INT NOT NULL,
                    y INT NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS forecast (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    temperature DOUBLE NOT NULL,
                    precipitation VARCHAR(255) NOT NULL,
                    sky VARCHAR(50) NOT NULL,
                    humidity DOUBLE NOT NULL,
                    precipitation_type VARCHAR(50) NOT NULL,
                    wind_dir VARCHAR(50) NOT NULL,
                    wind_speed DOUBLE NOT NULL,
                    date_time DATETIME NOT NULL,
                    type VARCHAR(20) NOT NULL,
                    precipitation_probability DOUBLE NOT NULL,
                    snow_accumulation VARCHAR(255) NOT NULL,
                    grid_id INT
                )
                """);
        jdbcTemplate.update("DELETE FROM forecast");
        jdbcTemplate.update("DELETE FROM grid");
    }

    @Test
    void writePersistsShortForecastRowsIntoMysqlSchema() {
        jdbcTemplate.update("INSERT INTO grid (x, y) VALUES (?, ?)", 60, 127);
        Integer gridId = jdbcTemplate.queryForObject(
                "SELECT id FROM grid WHERE x = ? AND y = ?",
                Integer.class,
                60,
                127
        );

        ShortForecastWriter writer = new ShortForecastWriter(namedParameterJdbcTemplate);
        writer.write(Chunk.of(new ShortForecastBatchItem(
                new ForecastGrid(gridId, 60, 127),
                List.of(row(gridId))
        )));

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM forecast WHERE grid_id = ? AND type = 'SHORT'",
                Integer.class,
                gridId
        );
        Double temperature = jdbcTemplate.queryForObject(
                "SELECT temperature FROM forecast WHERE grid_id = ? AND type = 'SHORT'",
                Double.class,
                gridId
        );

        assertThat(count).isEqualTo(1);
        assertThat(temperature).isEqualTo(24.0);
    }

    private ShortForecastRow row(int gridId) {
        return new ShortForecastRow(
                gridId,
                LocalDateTime.of(2026, 6, 22, 18, 0),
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
