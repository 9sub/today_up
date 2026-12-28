package org.example.todayup.worker.batch.forecast.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ForecastSchemaMigrationIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void createForecastTableWithoutUniqueKey() {
        jdbcTemplate.execute("DROP TABLE IF EXISTS forecast");
        jdbcTemplate.execute("""
                CREATE TABLE forecast (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    grid_id INT,
                    type VARCHAR(20) NOT NULL,
                    date_time DATETIME(6) NOT NULL
                )
                """);
    }

    @AfterEach
    void dropForecastTable() {
        jdbcTemplate.execute("DROP TABLE IF EXISTS forecast");
    }

    @Test
    void addsUniqueKeyOnce() {
        ForecastSchemaMigration migration = new ForecastSchemaMigration(jdbcTemplate);

        migration.run(null);
        migration.run(null);

        assertThat(uniqueKeyColumns()).containsExactly("grid_id", "type", "date_time");
    }

    @Test
    void stopsWhenDuplicateForecastsExist() {
        jdbcTemplate.update("""
                INSERT INTO forecast (grid_id, type, date_time)
                VALUES (1, 'SHORT', '2026-06-22 18:00:00'), (1, 'SHORT', '2026-06-22 18:00:00')
                """);

        assertThatThrownBy(() -> new ForecastSchemaMigration(jdbcTemplate).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Remove duplicate rows");
    }

    private List<String> uniqueKeyColumns() {
        return jdbcTemplate.queryForList("""
                SELECT column_name FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'forecast'
                  AND index_name = 'uk_forecast_grid_type_time' AND non_unique = 0
                ORDER BY seq_in_index
                """, String.class);
    }
}
