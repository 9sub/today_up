package org.example.todayup.worker.kma.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.todayup.worker.kma.mountain.MountainForecastApiCaller;
import org.example.todayup.worker.kma.shortterm.ShortForecastApiCaller;
import org.example.todayup.worker.kma.ultrashort.UltraShortForecastApiCaller;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ForecastApiCallerConfig {

    @Bean
    public UltraShortForecastApiCaller ultraShortForecastApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ){
        return new UltraShortForecastApiCaller(kmaPublicApiRestClient, objectMapper);
    }

    @Bean
    public ShortForecastApiCaller shortForecastApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ){
        return new ShortForecastApiCaller(kmaPublicApiRestClient, objectMapper);
    }

    @Bean
    public MountainForecastApiCaller mountainForecastApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ) {
        return new MountainForecastApiCaller(kmaPublicApiRestClient, objectMapper);
    }

}
