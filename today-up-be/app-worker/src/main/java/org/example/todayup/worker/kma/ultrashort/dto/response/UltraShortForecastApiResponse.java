package org.example.todayup.worker.kma.ultrashort.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UltraShortForecastApiResponse (
        @JsonProperty("response") UltraShortForecastApiResponsePayload response
){

    public UltraShortForecastHeader getHeader(){
        if(response == null){
            return null;
        }
        return response.header();
    }

    public UltraShortForecastBody getBody(){
        if(response == null){
            return null;
        }
        return response.body();
    }

}
