package org.example.todayup.worker.kma.mountain;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;
import org.example.todayup.worker.kma.common.ApiRequest;
import org.example.todayup.worker.kma.mountain.dto.response.MountainForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

public class MountainForecastApiCaller extends AbstractKmaApiCaller<MountainForecastItem> {

    private static final Logger log = LoggerFactory.getLogger(MountainForecastApiCaller.class);
    private static final int RAW_RESPONSE_LOG_LIMIT = 4000;
    private static final TypeReference<List<MountainForecastItem>> ITEM_LIST_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;

    public MountainForecastApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient);
        this.objectMapper = objectMapper;
    }

    @Override
    protected String getApiPath() {
        return "/api/typ08/getMountainWeather";
    }

    @Override
    public <T extends ApiRequest> List<MountainForecastItem> call(T request) {
        RawKmaResponse rawResponse = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(getApiPath())
                        .query(request.queryString())
                        .build())
                .exchange((httpRequest, httpResponse) -> new RawKmaResponse(
                        httpResponse.getStatusCode().value(),
                        httpResponse.getHeaders().getContentType(),
                        StreamUtils.copyToString(httpResponse.getBody(), StandardCharsets.UTF_8)
                ));

        if (rawResponse.body() == null || rawResponse.body().isBlank()) {
            log.warn("KMA mountain forecast returned empty body. status={}, contentType={}",
                    rawResponse.statusCode(), rawResponse.contentType());
            return List.of();
        }

        String body = rawResponse.body().stripLeading();
        if (!body.startsWith("[")) {
            log.warn("KMA mountain forecast returned non-list response. status={}, contentType={}, body={}",
                    rawResponse.statusCode(), rawResponse.contentType(), abbreviate(rawResponse.body()));
            return List.of();
        }

        try {
            return objectMapper.readValue(rawResponse.body(), ITEM_LIST_TYPE);
        } catch (JsonProcessingException exception) {
            log.warn("Failed to parse KMA mountain forecast JSON. status={}, contentType={}, body={}, reason={}",
                    rawResponse.statusCode(), rawResponse.contentType(), abbreviate(rawResponse.body()), exception.getMessage());
            return List.of();
        }
    }

    private String abbreviate(String body) {
        if (body == null) {
            return null;
        }
        String compactBody = body.replaceAll("\\s+", " ").trim();
        if (compactBody.length() <= RAW_RESPONSE_LOG_LIMIT) {
            return compactBody;
        }
        return compactBody.substring(0, RAW_RESPONSE_LOG_LIMIT) + "...";
    }

    private record RawKmaResponse(
            int statusCode,
            MediaType contentType,
            String body
    ) {
    }
}
