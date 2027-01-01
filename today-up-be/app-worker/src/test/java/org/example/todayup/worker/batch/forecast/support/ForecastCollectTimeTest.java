package org.example.todayup.worker.batch.forecast.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.FileSystemResource;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.util.PropertyPlaceholderHelper;

/** application.yml의 실행 시각과 요청할 발표 시각이 맞는지 본다. */
class ForecastCollectTimeTest {

    private static final LocalDate DATE = LocalDate.of(2027, 1, 1);

    @Test
    void shortForecastCollectsTheIssueOfTheSameHour() {
        List<LocalDateTime> runs = runsOf("chained-forecast-cron");

        assertThat(runs).hasSize(8).allSatisfy(run -> {
            // 스케줄러가 몇십 밀리초 일찍 시작할 때가 있다.
            ForecastApiTime issue = ForecastApiTimeUtil.getShortBaseTime(run.minusSeconds(1));
            assertThat(issue.baseDate()).isEqualTo("20270101");
            assertThat(issue.baseTime()).isEqualTo("%02d00".formatted(run.getHour()));
        });
    }

    @Test
    void ultraShortForecastCollectsTheIssueOfTheSameHourAndAvoidsShortForecast() {
        List<LocalDateTime> shortRuns = runsOf("chained-forecast-cron");
        List<LocalDateTime> runs = runsOf("ultra-short-forecast-cron");

        assertThat(runs).hasSize(48).doesNotContainAnyElementsOf(shortRuns).allSatisfy(run ->
                assertThat(ForecastApiTimeUtil.getUltraShortBaseTime(run.minusSeconds(1)).baseTime())
                        .startsWith("%02d".formatted(run.getHour())));
    }

    private List<LocalDateTime> runsOf(String name) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new FileSystemResource("src/main/resources/application.yml"));
        String value = yaml.getObject().getProperty("today-up.worker.scheduling." + name);
        CronExpression cron = CronExpression.parse(
                new PropertyPlaceholderHelper("${", "}", ":", null, true).replacePlaceholders(value, new Properties())
        );

        List<LocalDateTime> runs = new ArrayList<>();
        LocalDateTime run = cron.next(DATE.atStartOfDay().minusNanos(1));
        while (run.toLocalDate().equals(DATE)) {
            runs.add(run);
            run = cron.next(run);
        }
        return runs;
    }
}
