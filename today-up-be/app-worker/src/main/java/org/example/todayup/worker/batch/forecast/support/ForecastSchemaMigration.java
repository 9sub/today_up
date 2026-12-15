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
            jdbcTemplate.execute("ALTER TABLE sun_time MODIFY COLUMN sunset TIME NULL");
            log.info("Ensured sun_time.sunset column can be empty.");
        } catch (RuntimeException exception) {
            log.warn("Skip sun_time.sunset schema migration. reason={}", exception.getMessage());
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
    }
}
