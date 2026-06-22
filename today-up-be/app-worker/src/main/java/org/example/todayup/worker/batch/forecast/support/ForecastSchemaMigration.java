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
    }
}
