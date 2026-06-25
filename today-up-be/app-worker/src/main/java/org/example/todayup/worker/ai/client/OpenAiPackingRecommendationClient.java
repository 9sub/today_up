package org.example.todayup.worker.ai.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
public class OpenAiPackingRecommendationClient {

    private static final String INSTRUCTIONS = """
            당신은 한국 등산객을 위한 산행 준비물 추천 도우미입니다.
            입력으로 받은 산, 코스, 고도, 산행 시간대별 날씨만 근거로 준비물을 추천하세요.
            과장하지 말고, 한국어로 짧고 실용적으로 답하세요.
            essentials는 반드시 4~7개, optionalItems는 0~4개, cautionItems는 0~3개로 작성하세요.
            """;

    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final int maxCompletionTokens;
    private final String reasoningEffort;

    public OpenAiPackingRecommendationClient(
            @Value("${ai.openai.api-key:}") String apiKey,
            @Value("${ai.openai.base-url:https://gms.ssafy.io/gmsapi/api.openai.com/v1}") String baseUrl,
            @Value("${ai.openai.model:gpt-5}") String model,
            @Value("${ai.openai.connect-timeout:PT3S}") Duration connectTimeout,
            @Value("${ai.openai.read-timeout:PT60S}") Duration readTimeout,
            @Value("${ai.openai.max-completion-tokens:2000}") int maxCompletionTokens,
            @Value("${ai.openai.reasoning-effort:minimal}") String reasoningEffort
    ) {
        this.objectMapper = JsonMapper.builder().findAndAddModules().build();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.apiKey = apiKey;
        this.model = model;
        this.maxCompletionTokens = maxCompletionTokens;
        this.reasoningEffort = reasoningEffort;
    }

    public Optional<PackingRecommendationResponse> generate(PackingRecommendationRequest request) {
        if (!StringUtils.hasText(apiKey)) {
            log.debug("Skip AI packing recommendation because OpenAI API key is empty.");
            return Optional.empty();
        }

        String responseBody = restClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(createRequestBody(request))
                .exchange((requestEntity, response) -> {
                    String body = StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
                    if (response.getStatusCode().isError()) {
                        throw new IllegalStateException(
                                "OpenAI request failed. status=%s, responsePreview=%s"
                                        .formatted(response.getStatusCode(), preview(body))
                        );
                    }
                    return body;
                });

        String outputText = extractOutputText(parseResponse(responseBody));
        if (!StringUtils.hasText(outputText)) {
            log.warn("AI packing recommendation response did not contain message content. responsePreview={}",
                    preview(responseBody));
            throw new IllegalStateException("AI response did not contain message content.");
        }
        try {
            PackingRecommendationResponse recommendation = objectMapper.readValue(
                    stripJsonFence(outputText),
                    PackingRecommendationResponse.class
            );
            return Optional.of(new PackingRecommendationResponse(
                    recommendation.summary(),
                    recommendation.essentials(),
                    recommendation.optionalItems(),
                    recommendation.cautionItems(),
                    "AI"
            ));
        } catch (JsonProcessingException exception) {
            log.warn("Failed to parse AI packing recommendation. outputPreview={}", preview(outputText));
            throw new IllegalStateException("Failed to parse AI packing recommendation.", exception);
        }
    }

    private Map<String, Object> createRequestBody(PackingRecommendationRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("max_completion_tokens", maxCompletionTokens);
        if (supportsReasoningEffort(model)) {
            body.put("reasoning_effort", reasoningEffort);
        }
        body.put("response_format", Map.of("type", "json_object"));
        body.put("messages", List.of(
                Map.of(
                        "role", "developer",
                        "content", INSTRUCTIONS + "\n반드시 JSON만 출력하세요. 스키마: " + toJson(createResponseSchema())
                ),
                Map.of(
                        "role", "user",
                        "content", toJson(request)
                )
        ));
        return body;
    }

    private boolean supportsReasoningEffort(String model) {
        return StringUtils.hasText(model) && (
                model.startsWith("o")
                        || model.startsWith("gpt-5")
        );
    }

    private Map<String, Object> createResponseSchema() {
        Map<String, Object> stringArray = Map.of(
                "type", "array",
                "items", Map.of("type", "string")
        );
        return Map.of(
                "type", "object",
                "additionalProperties", false,
                "required", List.of("summary", "essentials", "optionalItems", "cautionItems", "source"),
                "properties", Map.of(
                        "summary", Map.of("type", "string"),
                        "essentials", stringArray,
                        "optionalItems", stringArray,
                        "cautionItems", stringArray,
                        "source", Map.of("type", "string")
                )
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Failed to serialize AI request value.", exception);
        }
    }

    private JsonNode parseResponse(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return null;
        }
        try {
            return objectMapper.readTree(responseBody);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to parse OpenAI response.", exception);
        }
    }

    private String extractOutputText(JsonNode response) {
        if (response == null || !response.has("choices")) {
            return null;
        }
        JsonNode choices = response.get("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            return null;
        }
        JsonNode content = choices.get(0).path("message").path("content");
        if (content.isTextual()) {
            return content.asText();
        }
        if (content.isArray()) {
            StringBuilder builder = new StringBuilder();
            for (JsonNode item : content) {
                if (item.has("text")) {
                    builder.append(item.get("text").asText());
                }
            }
            return builder.toString();
        }
        return null;
    }

    private String stripJsonFence(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```json") && trimmed.endsWith("```")) {
            return trimmed.substring(7, trimmed.length() - 3).trim();
        }
        if (trimmed.startsWith("```") && trimmed.endsWith("```")) {
            return trimmed.substring(3, trimmed.length() - 3).trim();
        }
        return trimmed;
    }

    private String preview(String text) {
        if (text == null) {
            return null;
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= 500) {
            return normalized;
        }
        return normalized.substring(0, 500) + "...";
    }
}
