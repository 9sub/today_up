package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record MidtermForecastItems<T>(
        @JsonProperty("item") List<T> item
) {
}
