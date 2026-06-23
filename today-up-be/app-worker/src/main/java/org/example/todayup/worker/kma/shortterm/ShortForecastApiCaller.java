package org.example.todayup.worker.kma.shortterm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;
import org.example.todayup.worker.kma.common.ApiRequest;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastApiResponse;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastBody;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastHeader;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

public class ShortForecastApiCaller extends AbstractKmaApiCaller<ShortForecastItem> {

    private static final Logger log = LoggerFactory.getLogger(ShortForecastApiCaller.class);
    private static final int RAW_RESPONSE_LOG_LIMIT = 4000;

    private final ObjectMapper objectMapper;

    public ShortForecastApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient);
        this.objectMapper = objectMapper;
    }

    @Override
    protected String getApiPath() {
        return "/api/typ02/openApi/VilageFcstInfoService_2.0/getVilageFcst";
    }

    @Override
    public <T extends ApiRequest> List<ShortForecastItem> call(T request) {
        RawKmaResponse rawResponse = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(getApiPath())
                        .query(request.queryString())
                        .build())
                .exchange((httpRequest, httpResponse) -> {
                    String body = StreamUtils.copyToString(httpResponse.getBody(), StandardCharsets.UTF_8);
                    return new RawKmaResponse(
                            httpResponse.getStatusCode().value(),
                            httpResponse.getHeaders().getContentType(),
                            body
                    );
                });

        log.info(
                "Short forecast raw response. status={}, contentType={}, body={}",
                rawResponse.statusCode(),
                rawResponse.contentType(),
                abbreviate(rawResponse.body())
        );

        if (rawResponse.body() == null || rawResponse.body().isBlank()) {
            log.warn(
                    "KMA short forecast returned empty body. status={}, contentType={}",
                    rawResponse.statusCode(),
                    rawResponse.contentType()
            );
            return List.of();
        }

        if (!isJson(rawResponse)) {
            log.warn(
                    "KMA short forecast returned non-JSON response. status={}, contentType={}, body={}",
                    rawResponse.statusCode(),
                    rawResponse.contentType(),
                    abbreviate(rawResponse.body())
            );
            return List.of();
        }

        ShortForecastApiResponse response;
        try {
            response = objectMapper.readValue(rawResponse.body(), ShortForecastApiResponse.class);
        } catch (JsonProcessingException exception) {
            log.warn(
                    "Failed to parse KMA short forecast JSON. status={}, contentType={}, body={}, reason={}",
                    rawResponse.statusCode(),
                    rawResponse.contentType(),
                    abbreviate(rawResponse.body()),
                    exception.getMessage()
            );
            return List.of();
        }

        if (response == null) {
            log.warn("KMA short forecast response is null after parsing.");
            return List.of();
        }

        ShortForecastHeader header = response.getHeader();
        if (header == null || !"00".equals(header.resultCode())) {
            log.warn(
                    "KMA short forecast failed. status={}, contentType={}, resultCode={}, resultMsg={}, body={}",
                    rawResponse.statusCode(),
                    rawResponse.contentType(),
                    header == null ? null : header.resultCode(),
                    header == null ? null : header.resultMsg(),
                    abbreviate(rawResponse.body())
            );
            return List.of();
        }

        return Optional.of(response)
                .map(ShortForecastApiResponse::getBody)
                .map(ShortForecastBody::getItems)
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
