package org.example.todayup.worker.kma.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.observation.ObservationRegistry;
import java.util.ArrayList;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(KmaApiProperties.class)
public class RestClientConfig {

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    @Bean
    public RestClient.Builder restClientBuilder(ObservationRegistry observationRegistry) {
        return RestClient.builder()
                .observationRegistry(observationRegistry)
                .messageConverters(converters -> converters.stream()
                        .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                        .map(MappingJackson2HttpMessageConverter.class::cast)
                        .forEach(converter -> {
                            ArrayList<MediaType> supportedMediaTypes =
                                    new ArrayList<>(converter.getSupportedMediaTypes());
                            if (!supportedMediaTypes.contains(MediaType.TEXT_PLAIN)) {
                                supportedMediaTypes.add(MediaType.TEXT_PLAIN);
                                converter.setSupportedMediaTypes(supportedMediaTypes);
                            }
                        }));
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
