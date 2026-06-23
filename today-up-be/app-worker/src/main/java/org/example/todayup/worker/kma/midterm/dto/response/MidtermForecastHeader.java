package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MidtermForecastHeader(
        @JsonProperty("resultCode") String resultCode,
        @JsonProperty("resultMsg") String resultMsg
) {
}
