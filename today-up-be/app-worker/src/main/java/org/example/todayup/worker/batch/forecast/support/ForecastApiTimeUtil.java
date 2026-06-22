package org.example.todayup.worker.batch.forecast.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class ForecastApiTimeUtil {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HHmm");

    private ForecastApiTimeUtil(){}

    public static ForecastApiTime getUltraShortBaseTime(LocalDateTime now){
        LocalDateTime availableDateTime = now.minusMinutes(20);
        int baseMinute = (availableDateTime.getMinute() / 10) * 10;
        LocalDateTime baseDateTime = availableDateTime
                .withMinute(baseMinute)
                .withSecond(0)
                .withNano(0);

        return new ForecastApiTime(
                baseDateTime.format(DATE_FORMATTER),
                baseDateTime.format(TIME_FORMATTER)
        );
    }

    public static ForecastApiTime getShortBaseTime(LocalDateTime now) {
        LocalDateTime availableDateTime = now.minusMinutes(20)
                .withMinute(0)
                .withSecond(0)
                .withNano(0);

        int hour = availableDateTime.getHour();
        int baseHour;
        if (hour < 2) {
            availableDateTime = availableDateTime.minusDays(1);
            baseHour = 23;
        } else if (hour < 5) {
            baseHour = 2;
        } else if (hour < 8) {
            baseHour = 5;
        } else if (hour < 11) {
            baseHour = 8;
        } else if (hour < 14) {
            baseHour = 11;
        } else if (hour < 17) {
            baseHour = 14;
        } else if (hour < 20) {
            baseHour = 17;
        } else if (hour < 23) {
            baseHour = 20;
        } else {
            baseHour = 23;
        }

        LocalDateTime baseDateTime = availableDateTime.withHour(baseHour);
        return new ForecastApiTime(
                baseDateTime.format(DATE_FORMATTER),
                baseDateTime.format(TIME_FORMATTER)
        );
    }
}
