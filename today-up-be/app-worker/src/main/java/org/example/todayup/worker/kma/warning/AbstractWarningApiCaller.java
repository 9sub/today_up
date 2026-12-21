package org.example.todayup.worker.kma.warning;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;
import org.example.todayup.worker.kma.common.ApiRequest;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;

/**
 * 특보는 빈 목록이 "내려진 특보 없음"이라는 뜻이다.
 * 그래서 다른 예보처럼 실패를 빈 목록으로 돌려주지 않고 예외를 던진다.
 */
abstract class AbstractWarningApiCaller<R> extends AbstractKmaApiCaller<R> {

    private static final int BODY_LOG_LIMIT = 300;

    private final ObjectMapper objectMapper;
    private final Class<R> itemType;

    AbstractWarningApiCaller(RestClient restClient, ObjectMapper objectMapper, Class<R> itemType) {
        super(restClient);
        this.objectMapper = objectMapper;
        this.itemType = itemType;
    }

    @Override
    public <T extends ApiRequest> List<R> call(T request) {
        String body = restClient.get()
                .uri(uriBuilder -> uriBuilder.path(getApiPath()).query(request.queryString()).build())
                .exchange((httpRequest, httpResponse) -> {
                    String text = StreamUtils.copyToString(httpResponse.getBody(), StandardCharsets.UTF_8);
                    if (httpResponse.getStatusCode().value() != 200) {
                        throw new KmaWarningResponseException("KMA returned status "
                                + httpResponse.getStatusCode().value() + ": " + abbreviate(text));
                    }
                    return text;
                });

        if (!body.stripLeading().startsWith("[")) {
            throw new KmaWarningResponseException("KMA returned a non-list body: " + abbreviate(body));
        }
        try {
            // 중간에 끊긴 응답은 배열이 닫히지 않아 여기서 걸린다.
            return objectMapper.readValue(body,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, itemType));
        } catch (JsonProcessingException exception) {
            throw new KmaWarningResponseException("KMA returned broken JSON: " + exception.getOriginalMessage(), exception);
        }
    }

    private String abbreviate(String body) {
        String compact = body.replaceAll("\\s+", " ").trim();
        return compact.length() <= BODY_LOG_LIMIT ? compact : compact.substring(0, BODY_LOG_LIMIT) + "...";
    }
}
