package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MidtermForecastPayload<T>(
        @JsonProperty("header") MidtermForecastHeader header,
        @JsonProperty("body") MidtermForecastBody<T> body
) {
}
