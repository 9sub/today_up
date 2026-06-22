package org.example.todayup.worker.kma.ultrashort.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UltraShortForecastApiResponsePayload (
        @JsonProperty("header") UltraShortForecastHeader header,
        @JsonProperty("body") UltraShortForecastBody body
){
}
