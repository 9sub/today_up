package org.example.todayup.mountain.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SunTimeTest {

    // 한국천문연구원 월별 천문현상 달력에 실린 2026년 서울의 일출·일몰이다.
    // https://astro.kasi.re.kr/life/pageView/7
    @ParameterizedTest
    @CsvSource({
            "2026-01-01, 07:47, 17:24",
            "2026-01-15, 07:46, 17:37",
            "2026-02-01, 07:36, 17:56",
            "2026-02-15, 07:22, 18:11",
            "2026-03-01, 07:04, 18:25",
            "2026-03-15, 06:44, 18:39",
            "2026-04-01, 06:18, 18:54",
            "2026-04-15, 05:58, 19:07",
            "2026-05-01, 05:37, 19:22",
            "2026-05-15, 05:23, 19:34",
            "2026-06-01, 05:13, 19:47",
            "2026-06-15, 05:10, 19:55",
            "2026-07-01, 05:14, 19:57",
            "2026-07-15, 05:22, 19:53",
            "2026-08-01, 05:36, 19:41",
            "2026-08-15, 05:48, 19:25",
            "2026-09-01, 06:02, 19:02",
            "2026-09-15, 06:14, 18:41",
            "2026-10-01, 06:27, 18:16",
            "2026-10-15, 06:40, 17:56",
            "2026-11-01, 06:57, 17:34",
            "2026-11-15, 07:11, 17:22",
            "2026-12-01, 07:28, 17:14",
            "2026-12-15, 07:39, 17:15"
    })
    void matchesOfficialCalendarWithinOneMinute(LocalDate date, LocalTime sunrise, LocalTime sunset) {
        SunTime sunTime = SunTime.of(date, 37.5665, 126.978);

        assertThat(sunTime.sunrise()).isCloseTo(sunrise, within(1, ChronoUnit.MINUTES));
        assertThat(sunTime.sunset()).isCloseTo(sunset, within(1, ChronoUnit.MINUTES));
    }

    @Test
    void easternMountainSeesSunriseEarlierThanWesternMountain() {
        LocalDate date = LocalDate.of(2026, 12, 15);

        SunTime juwangsan = SunTime.of(date, 36.3895, 129.1627);
        SunTime wolchulsan = SunTime.of(date, 34.7667, 126.7041);

        assertThat(juwangsan.sunrise()).isBefore(wolchulsan.sunrise());
        assertThat(juwangsan.sunset()).isBefore(wolchulsan.sunset());
    }
}
