package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MidtermTemperatureForecastItem(
        @JsonProperty("regId") String regId,
        @JsonProperty("taMin3") Double taMin3,
        @JsonProperty("taMax3") Double taMax3,
        @JsonProperty("taMin4") Double taMin4,
        @JsonProperty("taMax4") Double taMax4,
        @JsonProperty("taMin5") Double taMin5,
        @JsonProperty("taMax5") Double taMax5,
        @JsonProperty("taMin6") Double taMin6,
        @JsonProperty("taMax6") Double taMax6,
        @JsonProperty("taMin7") Double taMin7,
        @JsonProperty("taMax7") Double taMax7,
        @JsonProperty("taMin8") Double taMin8,
        @JsonProperty("taMax8") Double taMax8,
        @JsonProperty("taMin9") Double taMin9,
        @JsonProperty("taMax9") Double taMax9,
        @JsonProperty("taMin10") Double taMin10,
        @JsonProperty("taMax10") Double taMax10
) {
}
