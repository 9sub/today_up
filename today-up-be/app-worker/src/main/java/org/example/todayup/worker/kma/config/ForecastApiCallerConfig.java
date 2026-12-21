package org.example.todayup.worker.kma.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.example.todayup.worker.kma.midterm.MidtermLandForecastApiCaller;
import org.example.todayup.worker.kma.midterm.MidtermTemperatureForecastApiCaller;
import org.example.todayup.worker.kma.mountain.MountainForecastApiCaller;
import org.example.todayup.worker.kma.shortterm.ShortForecastApiCaller;
import org.example.todayup.worker.kma.ultrashort.UltraShortForecastApiCaller;
import org.example.todayup.worker.kma.warning.CurrentWarningApiCaller;
import org.example.todayup.worker.kma.warning.WarningRegionApiCaller;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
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
        // 정상 응답은 약 4초에 오고, 실패할 때는 50초 가까이 붙잡고 있어 먼저 끊는다.
        return new MountainForecastApiCaller(
                withReadTimeout(kmaPublicApiRestClient, Duration.ofSeconds(15)),
                objectMapper
        );
    }

    @Bean
    public CurrentWarningApiCaller currentWarningApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ) {
        return new CurrentWarningApiCaller(
                withReadTimeout(kmaPublicApiRestClient, Duration.ofSeconds(10)),
                objectMapper
        );
    }

    @Bean
    public WarningRegionApiCaller warningRegionApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ) {
        return new WarningRegionApiCaller(
                withReadTimeout(kmaPublicApiRestClient, Duration.ofSeconds(10)),
                objectMapper
        );
    }

    @Bean
    public MidtermLandForecastApiCaller midtermLandForecastApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ) {
        return new MidtermLandForecastApiCaller(kmaPublicApiRestClient, objectMapper);
    }

    @Bean
    public MidtermTemperatureForecastApiCaller midtermTemperatureForecastApiCaller(
            RestClient kmaPublicApiRestClient,
            ObjectMapper objectMapper
    ) {
        return new MidtermTemperatureForecastApiCaller(kmaPublicApiRestClient, objectMapper);
    }

    private RestClient withReadTimeout(RestClient restClient, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(readTimeout);
        return restClient.mutate().requestFactory(requestFactory).build();
    }
}
