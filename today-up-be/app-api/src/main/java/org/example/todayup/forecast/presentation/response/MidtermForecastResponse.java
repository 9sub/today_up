package org.example.todayup.forecast.presentation.response;

/** 단기예보가 아직 없는 날짜의 날씨. 산이 아니라 시도 단위 예보라 지역 이름을 함께 준다. */
public record MidtermForecastResponse(
        String regionName,
        String weather,
        String sky,
        String precipitationType,
        Integer precipitationProbability
) {
}
