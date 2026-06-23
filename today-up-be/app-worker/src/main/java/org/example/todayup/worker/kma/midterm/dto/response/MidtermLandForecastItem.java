package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MidtermLandForecastItem(
        @JsonProperty("regId") String regId,
        @JsonProperty("rnSt3Am") Integer rnSt3Am,
        @JsonProperty("rnSt3Pm") Integer rnSt3Pm,
        @JsonProperty("rnSt4Am") Integer rnSt4Am,
        @JsonProperty("rnSt4Pm") Integer rnSt4Pm,
        @JsonProperty("rnSt5Am") Integer rnSt5Am,
        @JsonProperty("rnSt5Pm") Integer rnSt5Pm,
        @JsonProperty("rnSt6Am") Integer rnSt6Am,
        @JsonProperty("rnSt6Pm") Integer rnSt6Pm,
        @JsonProperty("rnSt7Am") Integer rnSt7Am,
        @JsonProperty("rnSt7Pm") Integer rnSt7Pm,
        @JsonProperty("rnSt8") Integer rnSt8,
        @JsonProperty("rnSt9") Integer rnSt9,
        @JsonProperty("rnSt10") Integer rnSt10,
        @JsonProperty("wf3Am") String wf3Am,
        @JsonProperty("wf3Pm") String wf3Pm,
        @JsonProperty("wf4Am") String wf4Am,
        @JsonProperty("wf4Pm") String wf4Pm,
        @JsonProperty("wf5Am") String wf5Am,
        @JsonProperty("wf5Pm") String wf5Pm,
        @JsonProperty("wf6Am") String wf6Am,
        @JsonProperty("wf6Pm") String wf6Pm,
        @JsonProperty("wf7Am") String wf7Am,
        @JsonProperty("wf7Pm") String wf7Pm,
        @JsonProperty("wf8") String wf8,
        @JsonProperty("wf9") String wf9,
        @JsonProperty("wf10") String wf10
) {
}
