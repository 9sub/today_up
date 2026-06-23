package org.example.todayup.worker.kma.shortterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ShortForecastApiResponse(
        @JsonProperty("response") ShortForecastApiResponsePayload response
) {

    public ShortForecastHeader getHeader() {
        if (response == null) {
            return null;
        }
        return response.header();
    }

    public ShortForecastBody getBody() {
        if (response == null) {
            return null;
        }
        return response.body();
    }
}
