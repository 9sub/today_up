package org.example.todayup.worker.kma.ultrashort;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;

import org.example.todayup.worker.kma.common.ApiRequest;
import org.example.todayup.worker.kma.ultrashort.dto.response.UltraShortForecastApiResponse;
import org.example.todayup.worker.kma.ultrashort.dto.response.UltraShortForecastBody;
import org.example.todayup.worker.kma.ultrashort.dto.response.UltraShortForecastHeader;
import org.example.todayup.worker.kma.ultrashort.dto.response.UltraShortForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;
import java.nio.charset.StandardCharsets;

public abstract class AbstractUltraShortForecastApiCaller extends AbstractKmaApiCaller<UltraShortForecastItem> {

    private static final Logger log = LoggerFactory.getLogger(AbstractUltraShortForecastApiCaller.class);
    private static final int RAW_RESPONSE_LOG_LIMIT = 4000;

    private final ObjectMapper objectMapper;

    protected AbstractUltraShortForecastApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient);
        this.objectMapper = objectMapper;
    }

    @Override
    public <T extends ApiRequest> List<UltraShortForecastItem> call(T request){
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
            log.warn("KMA ultra short forecast returned empty body. status={}, contentType={}",
                    rawResponse.statusCode(), rawResponse.contentType());
            return List.of();
        }

        if (!isJson(rawResponse)) {
            log.warn("KMA ultra short forecast returned non-JSON response. status={}, contentType={}, body={}",
                    rawResponse.statusCode(), rawResponse.contentType(), abbreviate(rawResponse.body()));
            return List.of();
        }

        UltraShortForecastApiResponse response;
        try {
            response = objectMapper.readValue(rawResponse.body(), UltraShortForecastApiResponse.class);
        } catch (JsonProcessingException exception) {
            log.warn("Failed to parse KMA ultra short forecast JSON. status={}, contentType={}, body={}, reason={}",
                    rawResponse.statusCode(), rawResponse.contentType(), abbreviate(rawResponse.body()), exception.getMessage());
            return List.of();
        }

        UltraShortForecastHeader header = response.getHeader();
        if (header == null || !"00".equals(header.resultCode())) {
            log.warn("KMA ultra short forecast failed. status={}, contentType={}, resultCode={}, resultMsg={}, body={}",
                    rawResponse.statusCode(),
                    rawResponse.contentType(),
                    header == null ? null : header.resultCode(),
                    header == null ? null : header.resultMsg(),
                    abbreviate(rawResponse.body()));
            return List.of();
        }

        return Optional.of(response)
                .map(UltraShortForecastApiResponse::getBody)
                .map(UltraShortForecastBody::getItems)
                .orElse(List.of());
    }

    private boolean isJson(RawKmaResponse response) {
        String body = response.body().stripLeading();
        MediaType contentType = response.contentType();
        return body.startsWith("{")
                || body.startsWith("[")
                || (contentType != null && MediaType.APPLICATION_JSON.isCompatibleWith(contentType));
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
