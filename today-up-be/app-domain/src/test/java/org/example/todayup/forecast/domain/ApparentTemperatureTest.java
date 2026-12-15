package org.example.todayup.forecast.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ApparentTemperatureTest {

    private static final LocalDate WINTER = LocalDate.of(2026, 12, 15);
    private static final LocalDate SUMMER = LocalDate.of(2026, 7, 15);

    @ParameterizedTest
    @CsvSource({
            "-4.0, 1.3, -6.0",
            "-10.0, 1.3, -12.7",
            "0.0, 5.0, -4.9",
            "10.0, 5.0, 7.6"
    })
    void usesWinterFormulaWhenColdAndWindy(double temperature, double windSpeed, double expected) {
        assertThat(ApparentTemperature.calculate(WINTER, temperature, windSpeed, 50.0)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "-3.0, 0.0",
            "-3.0, 1.2",
            "10.1, 5.0",
            "15.0, 1.0"
    })
    void usesActualTemperatureOutsideWinterCondition(double temperature, double windSpeed) {
        assertThat(ApparentTemperature.calculate(WINTER, temperature, windSpeed, 50.0)).isEqualTo(temperature);
    }

    @ParameterizedTest
    @CsvSource({
            "30.0, 50.0, 29.5",
            "30.0, 80.0, 32.1",
            "33.0, 80.0, 35.2"
    })
    void usesSummerFormulaWithHumidity(double temperature, double humidity, double expected) {
        assertThat(ApparentTemperature.calculate(SUMMER, temperature, 5.0, humidity)).isEqualTo(expected);
    }

    @Test
    void switchesFormulaInMayAndOctober() {
        assertThat(ApparentTemperature.calculate(LocalDate.of(2026, 4, 30), 20.0, 1.0, 80.0)).isEqualTo(20.0);
        assertThat(ApparentTemperature.calculate(LocalDate.of(2026, 5, 1), 20.0, 1.0, 80.0)).isEqualTo(21.9);
        assertThat(ApparentTemperature.calculate(LocalDate.of(2026, 9, 30), 20.0, 1.0, 80.0)).isEqualTo(21.9);
        assertThat(ApparentTemperature.calculate(LocalDate.of(2026, 10, 1), 20.0, 1.0, 80.0)).isEqualTo(20.0);
    }
}
