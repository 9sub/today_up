package org.example.todayup.worker.kma.midterm.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MidtermForecastBody<T>(
        @JsonProperty("items") MidtermForecastItems<T> items
) {

    public List<T> getItems() {
        if (items == null || items.item() == null) {
            return List.of();
        }
        return items.item();
    }
}
