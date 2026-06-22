package org.example.todayup.worker.kma.mountain.dto.response;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.LocalTime;

public record MountainForecastItem(
        @JsonProperty("baseDate") String baseDate,
        @JsonProperty("bastTime") @JsonAlias("baseTime") String baseTime,
        @JsonProperty("category") String category,
        @JsonProperty("fcstBase") @JsonFormat(pattern = "yyyyMMdd") LocalDate forecastDate,
        @JsonProperty("fcstTime") @JsonFormat(pattern = "HHmm") LocalTime forecastTime,
        @JsonProperty("fcstValue") String forecastValue,
        @JsonProperty("nx") Integer nx,
        @JsonProperty("ny") Integer ny,
        @JsonProperty("lat") String latitude,
        @JsonProperty("lon") String longitude,
        @JsonProperty("alt") String altitude,
        @JsonProperty("stn_nm") String stationName
) {
}
