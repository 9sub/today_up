package org.example.todayup.worker.kma.ultrashort.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UltraShortForecastBody(
        @JsonProperty("dataType") String dataType,
        @JsonProperty("items") UltraShortForecastItems items,
        @JsonProperty("pageNo") int pageNo,
        @JsonProperty("numOfRows") int numOfRows,
        @JsonProperty("totalCount") int totalCount
){
    public List<UltraShortForecastItem> getItems(){
        if(items == null || items.item() == null){
            return List.of();
        }
        return items.item();
    }
}
