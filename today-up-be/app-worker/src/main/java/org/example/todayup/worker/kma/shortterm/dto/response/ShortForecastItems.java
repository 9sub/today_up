package org.example.todayup.worker.kma.shortterm.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ShortForecastItems(
        @JsonProperty("item") List<ShortForecastItem> item
) {
}
