package org.example.todayup.worker.batch.forecast.ultrashort.dto;


import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;

import java.time.LocalDateTime;

public record UltraShortForecastRow (
        int gridId,
        LocalDateTime dateTime,
        ForecastType type,
        double temperature,
        String precipitation, // RN1 1시간 강수량
        Sky sky,
        double humidity, //REH 상대습도
        PrecipitationType precipitationType, //pty 강수 형태
        WindDirection windDir, // VEC 풍향
        double windSpeed,
        double precipitationProbability, //단기예보 강수확률 이거 없앨까말까
        String snowAccumulation // 단기예보 1시간 신적설 이거 없앨까말까
){
}
