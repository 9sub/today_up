package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MidtermForecastResponse<T>(
        @JsonProperty("response") MidtermForecastPayload<T> response
) {

    public MidtermForecastHeader getHeader() {
        if (response == null) {
            return null;
        }
        return response.header();
    }

    public MidtermForecastBody<T> getBody() {
        if (response == null) {
            return null;
        }
        return response.body();
    }
}
