package org.example.todayup.worker.kma.shortterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ShortForecastApiResponsePayload(
        @JsonProperty("header") ShortForecastHeader header,
        @JsonProperty("body") ShortForecastBody body
) {
}
