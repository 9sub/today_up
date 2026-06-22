package org.example.todayup.worker.batch.forecast.ultrashort.dto;


import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;

import java.time.LocalDateTime;

public record UltraShortForecastRow (
        int gridId,
        LocalDateTime dateTime,
        double temperature,
        String precipitation, // RN1 1시간 강수량
        Sky sky,
        double humidity, //REH 상대습도
        PrecipitationType precipitationType, //pty 강수 형태
        WindDirection windDir, // VEC 풍향
        double windSpeed
){
}
