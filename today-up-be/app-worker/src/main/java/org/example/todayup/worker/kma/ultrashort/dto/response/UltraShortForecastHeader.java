package org.example.todayup.worker.kma.ultrashort.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UltraShortForecastHeader (
        @JsonProperty("resultCode") String resultCode,
        @JsonProperty("resultMsg") String resultMsg
){
}
