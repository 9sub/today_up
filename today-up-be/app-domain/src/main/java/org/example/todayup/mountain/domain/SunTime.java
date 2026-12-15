package org.example.todayup.mountain.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/**
 * 날짜와 위도·경도로 계산한 일출·일몰 시각(한국 시각).
 *
 * <p>해가 가장 높이 뜨는 시각에서 낮 길이의 절반을 빼고 더한다. 태양의 위치는 날짜만으로 정해지므로 받아올 데이터가 없다.
 * 지평선이 평평하다고 보므로 산 높이와 주변 봉우리는 반영되지 않는다.
 */
public record SunTime(LocalTime sunrise, LocalTime sunset) {

    private static final LocalDate BASE_DATE = LocalDate.of(2000, 1, 1);
    private static final double KOREA_STANDARD_LONGITUDE = 135.0;
    private static final double MINUTES_PER_DEGREE = 4.0;
    private static final double MINUTES_PER_DAY = 1440.0;
    private static final double NOON_MINUTES = 720.0;
    // 태양의 윗부분이 지평선에 걸리는 순간의 높이. 한국천문연구원 계산기와 같은 값이다.
    private static final double HORIZON_ALTITUDE = -0.8333;
    private static final int REPEAT_COUNT = 3;

    public static SunTime of(LocalDate date, double latitude, double longitude) {
        return new SunTime(
                calculate(date, latitude, longitude, -1),
                calculate(date, latitude, longitude, 1)
        );
    }

    // 태양은 하루 사이에도 조금 움직인다. 정오의 위치로 시각을 구한 뒤, 그 시각의 위치로 다시 구한다.
    private static LocalTime calculate(LocalDate date, double latitude, double longitude, int direction) {
        // 2000년 1월 1일 21시(세계시 정오)부터 이 날짜의 한국 시각 0시까지 지난 날 수
        double daysAtMidnight = ChronoUnit.DAYS.between(BASE_DATE, date) - 0.5 - 9.0 / 24.0;
        double minutes = NOON_MINUTES;
        for (int i = 0; i < REPEAT_COUNT; i++) {
            SunPosition sun = SunPosition.at(daysAtMidnight + minutes / MINUTES_PER_DAY);
            double highestMinutes = NOON_MINUTES
                    - MINUTES_PER_DEGREE * (longitude - KOREA_STANDARD_LONGITUDE)
                    - MINUTES_PER_DEGREE * sun.timeDifference();
            minutes = highestMinutes + direction * MINUTES_PER_DEGREE * halfDayAngle(latitude, sun.tilt());
        }
        return LocalTime.MIDNIGHT.plusMinutes(Math.round(minutes));
    }

    private static double halfDayAngle(double latitude, double tilt) {
        return Math.toDegrees(Math.acos(
                (sin(HORIZON_ALTITUDE) - sin(latitude) * sin(tilt)) / (cos(latitude) * cos(tilt))
        ));
    }

    /**
     * @param tilt           해의 기울기(적위). 북쪽이 양수이고 단위는 도
     * @param timeDifference 해가 가장 높은 시각이 평균보다 얼마나 이른지(균시차). 단위는 도이며 1도가 4분
     */
    private record SunPosition(double tilt, double timeDifference) {

        // 숫자는 천문 계산에서 널리 쓰는 태양 위치 공식의 상수다.
        private static SunPosition at(double days) {
            double meanLongitude = 280.46646 + 0.98564736 * days;
            double anomaly = 357.52911 + 0.98560028 * days;
            double moonNode = 125.04 - 0.0529538 * days;
            double sunLongitude = meanLongitude
                    + 1.914602 * sin(anomaly)
                    + 0.019993 * sin(2 * anomaly)
                    + 0.000289 * sin(3 * anomaly)
                    - 0.00569
                    - 0.00478 * sin(moonNode);
            double axisTilt = 23.439291 - 0.000000356 * days + 0.00256 * cos(moonNode);

            double tilt = Math.toDegrees(Math.asin(sin(axisTilt) * sin(sunLongitude)));
            double rightAscension = Math.toDegrees(Math.atan2(
                    cos(axisTilt) * sin(sunLongitude),
                    cos(sunLongitude)
            ));
            return new SunPosition(tilt, Math.IEEEremainder(meanLongitude - 0.0057183 - rightAscension, 360.0));
        }
    }

    private static double sin(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }

    private static double cos(double degrees) {
        return Math.cos(Math.toRadians(degrees));
    }
}
