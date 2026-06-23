package org.example.todayup.worker.kma.midterm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;
import org.example.todayup.worker.kma.common.ApiRequest;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermForecastBody;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermForecastHeader;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermForecastResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

abstract class AbstractMidtermForecastApiCaller<R> extends AbstractKmaApiCaller<R> {

    private static final Logger log = LoggerFactory.getLogger(AbstractMidtermForecastApiCaller.class);
    private static final int RAW_RESPONSE_LOG_LIMIT = 4000;

    private final ObjectMapper objectMapper;
    private final TypeReference<MidtermForecastResponse<R>> responseType;
    private final String logName;

    protected AbstractMidtermForecastApiCaller(
            RestClient restClient,
            ObjectMapper objectMapper,
            TypeReference<MidtermForecastResponse<R>> responseType,
            String logName
    ) {
        super(restClient);
        this.objectMapper = objectMapper;
        this.responseType = responseType;
        this.logName = logName;
    }

    @Override
    public <T extends ApiRequest> List<R> call(T request) {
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
            log.warn("KMA {} midterm forecast returned empty body. status={}, contentType={}",
                    logName, rawResponse.statusCode(), rawResponse.contentType());
            return List.of();
        }

        if (!isJson(rawResponse)) {
            log.warn("KMA {} midterm forecast returned non-JSON response. status={}, contentType={}, body={}",
                    logName, rawResponse.statusCode(), rawResponse.contentType(), abbreviate(rawResponse.body()));
            return List.of();
        }

        MidtermForecastResponse<R> response;
        try {
            response = objectMapper.readValue(rawResponse.body(), responseType);
        } catch (JsonProcessingException exception) {
            log.warn("Failed to parse KMA {} midterm forecast JSON. status={}, contentType={}, body={}, reason={}",
                    logName, rawResponse.statusCode(), rawResponse.contentType(), abbreviate(rawResponse.body()), exception.getMessage());
            return List.of();
        }

        MidtermForecastHeader header = response.getHeader();
        if (header == null || !"00".equals(header.resultCode())) {
            log.warn("KMA {} midterm forecast failed. status={}, contentType={}, resultCode={}, resultMsg={}, body={}",
                    logName,
                    rawResponse.statusCode(),
                    rawResponse.contentType(),
                    header == null ? null : header.resultCode(),
                    header == null ? null : header.resultMsg(),
                    abbreviate(rawResponse.body()));
            return List.of();
        }

        return Optional.of(response)
                .map(MidtermForecastResponse::getBody)
                .map(MidtermForecastBody::getItems)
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
