package org.example.todayup.worker.kma.config;


import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "kma.api")
public record KmaApiProperties (
        String baseUrl,
        String key,
        String mountainKey,
        String shortKey,
        String ultraKey,
        String midtermKey,
        String midtermTargets,
        int ultraRows,
        int shortRows
){
    public KmaApiProperties{
        if(baseUrl == null || baseUrl.isBlank()){
            baseUrl = "https://apihub.kma.go.kr";
        }
        if(ultraRows <= 0){
            ultraRows = 1000;
        }
        if(shortRows <= 0){
            shortRows = 1500;
        }
    }

    public String mountainKeyOrDefault() {
        return firstNonBlank(mountainKey, key);
    }

    public String shortKeyOrDefault() {
        return firstNonBlank(shortKey, key);
    }

    public String ultraKeyOrDefault() {
        return firstNonBlank(ultraKey, key);
    }

    public String midtermKeyOrDefault() {
        return firstNonBlank(midtermKey, key);
    }

    private String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary;
        }
        return fallback;
    }
}
