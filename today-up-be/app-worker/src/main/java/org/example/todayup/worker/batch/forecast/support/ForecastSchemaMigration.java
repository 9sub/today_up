package org.example.todayup.worker.batch.forecast.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ForecastSchemaMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ForecastSchemaMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public ForecastSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute("ALTER TABLE forecast MODIFY COLUMN type VARCHAR(20) NOT NULL");
            log.info("Ensured forecast.type column can store SHORT and MOUNTAIN forecast types.");
        } catch (RuntimeException exception) {
            log.warn("Skip forecast.type schema migration. reason={}", exception.getMessage());
        }

        try {
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS midterm_forecast (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        land_reg_id VARCHAR(20) NOT NULL,
                        temperature_reg_id VARCHAR(20) NOT NULL,
                        region_name VARCHAR(100) NOT NULL,
                        tm_fc VARCHAR(12) NOT NULL,
                        forecast_date DATE NOT NULL,
                        period VARCHAR(10) NOT NULL,
                        forecast_text VARCHAR(100),
                        precipitation_probability INT,
                        min_temperature DOUBLE,
                        max_temperature DOUBLE,
                        UNIQUE KEY uk_midterm_forecast (land_reg_id, tm_fc, forecast_date, period)
                    )
                    """);
            log.info("Ensured midterm_forecast table exists.");
        } catch (RuntimeException exception) {
            log.warn("Skip midterm_forecast schema migration. reason={}", exception.getMessage());
        }

        ensureUniqueForecast();
    }

    // 예보 저장은 이 제약으로 이미 있는 예보를 알아본다. API 서버보다 먼저 켜져도 제약이 있어야 해서 여기서도 만든다.
    private void ensureUniqueForecast() {
        if (!hasForecastTable() || hasUniqueForecastKey()) {
            return;
        }
        try {
            jdbcTemplate.execute("""
                    ALTER TABLE forecast
                    ADD CONSTRAINT uk_forecast_grid_type_time UNIQUE (grid_id, type, date_time)
                    """);
            log.info("Added unique constraint uk_forecast_grid_type_time.");
        } catch (RuntimeException exception) {
            // API 서버가 같은 순간에 만들었으면 괜찮다. 제약 없이 저장하면 예보가 중복되므로 시작을 멈춘다.
            if (!hasUniqueForecastKey()) {
                throw new IllegalStateException(
                        "Cannot add uk_forecast_grid_type_time. Remove duplicate rows from the forecast table first.",
                        exception
                );
            }
        }
    }

    private boolean hasForecastTable() {
        return exists("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name = 'forecast'
                """);
    }

    private boolean hasUniqueForecastKey() {
        return exists("""
                SELECT COUNT(*) FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'forecast'
                  AND index_name = 'uk_forecast_grid_type_time'
                """);
    }

    private boolean exists(String countSql) {
        Integer count = jdbcTemplate.queryForObject(countSql, Integer.class);
        return count != null && count > 0;
    }
}
