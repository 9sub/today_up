package org.example.todayup.forecast.domain;

import java.time.LocalDate;
import java.time.Month;

/**
 * 기상청 공식으로 구하는 체감온도.
 *
 * <p>겨울(10~4월) 공식은 기온이 10도 이하이고 바람이 초속 1.3m 이상일 때만 쓴다. 이 조건을 벗어나면 기상청도 값을 내지 않으며,
 * 공식에 그대로 넣으면 엉뚱한 값이 나오므로 실제 기온을 쓴다. 여름(5~9월)은 기온과 습도로 구한다.
 * 출처: https://data.kma.go.kr/climate/windChill/selectWindChillChart.do?pgmNo=111
 */
public final class ApparentTemperature {

    private static final double WINTER_MAX_TEMPERATURE = 10.0;
    private static final double WINTER_MIN_WIND_SPEED = 1.3;

    private ApparentTemperature() {
    }

    /**
     * @param windSpeed 풍속(m/s)
     * @param humidity  상대습도(%)
     */
    public static double calculate(LocalDate date, double temperature, double windSpeed, double humidity) {
        if (isSummer(date)) {
            return roundOneDecimal(summer(temperature, humidity));
        }
        if (temperature <= WINTER_MAX_TEMPERATURE && windSpeed >= WINTER_MIN_WIND_SPEED) {
            return roundOneDecimal(winter(temperature, windSpeed));
        }
        return temperature;
    }

    private static boolean isSummer(LocalDate date) {
        return date.getMonth().compareTo(Month.MAY) >= 0 && date.getMonth().compareTo(Month.SEPTEMBER) <= 0;
    }

    private static double winter(double temperature, double windSpeed) {
        double windFactor = Math.pow(windSpeed * 3.6, 0.16);
        return 13.12 + 0.6215 * temperature - 11.37 * windFactor + 0.3965 * windFactor * temperature;
    }

    private static double summer(double temperature, double humidity) {
        double wetBulb = wetBulbTemperature(temperature, humidity);
        return -0.2442
                + 0.55399 * wetBulb
                + 0.45535 * temperature
                - 0.0022 * wetBulb * wetBulb
                + 0.00278 * wetBulb * temperature
                + 3.0;
    }

    // 젖은 천으로 감싼 온도계가 가리키는 온도(습구온도)를 기온과 습도로 구한다.
    private static double wetBulbTemperature(double temperature, double humidity) {
        return temperature * Math.atan(0.151977 * Math.sqrt(humidity + 8.313659))
                + Math.atan(temperature + humidity)
                - Math.atan(humidity - 1.67633)
                + 0.00391838 * Math.pow(humidity, 1.5) * Math.atan(0.023101 * humidity)
                - 4.686035;
    }

    private static double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
