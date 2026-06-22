package org.example.todayup.worker.kma.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(KmaApiProperties.class)
public class RestClientConfig {

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public RestClient KmaPublicApiRestClient(
            RestClient.Builder restClientBuilder,
            KmaApiProperties kmaApiProperties
    ){
        return restClientBuilder
                .baseUrl(kmaApiProperties.baseUrl())
                .build();
    }

}
