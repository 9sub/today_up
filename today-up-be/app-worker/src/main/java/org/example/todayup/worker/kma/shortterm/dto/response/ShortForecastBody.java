package org.example.todayup.worker.kma.shortterm.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ShortForecastBody(
        @JsonProperty("items") ShortForecastItems items
) {

    public List<ShortForecastItem> getItems() {
        if (items == null || items.item() == null) {
            return List.of();
        }
        return items.item();
    }
}
