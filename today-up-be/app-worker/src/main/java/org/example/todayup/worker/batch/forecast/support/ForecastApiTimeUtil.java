package org.example.todayup.worker.batch.forecast.support;

import java.time.LocalDate;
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

}
