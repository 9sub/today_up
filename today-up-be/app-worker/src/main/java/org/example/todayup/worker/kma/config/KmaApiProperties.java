package org.example.todayup.worker.kma.config;


import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "kma.api")
public record KmaApiProperties (
        String baseUrl,
        String key,
        int ultraRows
){
    public KmaApiProperties{
        if(baseUrl == null || baseUrl.isBlank()){
            baseUrl = "https://apihub.kma.go.kr";
        }
        if(ultraRows <= 0){
            ultraRows = 1000;
        }
    }
}
