package org.example.todayup.worker.ai.client;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.Timeout;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Claude에게 산행 준비물 추천을 요청한다. */
@Slf4j
@Component
public class ClaudePackingRecommendationClient {

    private static final String INSTRUCTIONS = """
            당신은 한국 등산객을 위한 산행 준비물 추천 도우미입니다.
            입력으로 받은 산, 코스, 고도, 산행 시간대별 날씨만 근거로 삼고 과장하지 마세요.
            휴대폰 화면에서 한눈에 읽는 글이므로 한국어로 아주 짧게 답하세요.

            summary: 이 산행에서 가장 조심할 점 하나만 40자 이내의 한 문장으로 쓰세요.
            산과 코스 이름, 거리, 시각, 기온은 화면에 따로 나오니 쓰지 마세요.
            특별히 조심할 점이 없으면 산행하기 좋은 날씨라고 쓰세요.

            essentials: 날씨와 시간대 때문에 꼭 필요한 준비물을 중요한 것부터 3~5개 쓰세요.
            한 항목에는 물건 하나의 이름만 10자 이내로 쓰고, 설명이나 괄호를 붙이지 마세요. "방한 장갑"처럼 띄어 쓰세요.
            등산화나 배낭처럼 누구나 챙기는 것은 빼세요.
            """;

    private final ObjectMapper objectMapper;
    /** API 키가 없으면 null이고, 이때는 Claude를 부르지 않는다. */
    private final AnthropicClient client;
    private final String model;
    private final BetaOutputConfig.Effort effort;
    private final long maxTokens;

    public ClaudePackingRecommendationClient(
            @Value("${ai.claude.api-key:}") String apiKey,
            @Value("${ai.claude.base-url:https://api.anthropic.com}") String baseUrl,
            @Value("${ai.claude.model:claude-opus-5-6}") String model,
            @Value("${ai.claude.effort:low}") String effort,
            @Value("${ai.claude.max-tokens:8000}") long maxTokens,
            @Value("${ai.claude.connect-timeout:PT3S}") Duration connectTimeout,
            @Value("${ai.claude.timeout:PT50S}") Duration timeout,
            @Value("${ai.claude.max-retries:1}") int maxRetries
    ) {
        this.objectMapper = JsonMapper.builder()
                .findAndAddModules()
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
        this.client = StringUtils.hasText(apiKey)
                ? AnthropicOkHttpClient.builder()
                        .apiKey(apiKey)
                        .baseUrl(baseUrl)
                        .timeout(Timeout.builder()
                                .connect(connectTimeout)
                                .read(timeout)
                                .request(timeout)
                                .build())
                        .maxRetries(maxRetries)
                        .build()
                : null;
        this.model = model;
        this.effort = BetaOutputConfig.Effort.of(effort);
        this.maxTokens = maxTokens;
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }

    public Optional<PackingRecommendationResponse> generate(PackingRecommendationRequest request) {
        if (client == null) {
            log.debug("Skip AI packing recommendation because Claude API key is empty.");
            return Optional.empty();
        }

        try {
            Recommendation recommendation = readRecommendation(client.beta().messages().create(createParams(request)));
            return Optional.of(new PackingRecommendationResponse(
                    recommendation.summary(),
                    recommendation.essentials(),
                    "AI"
            ));
        } catch (AnthropicServiceException exception) {
            // 이 예외의 메시지는 화면에 보일 수 있으므로, 결제나 키에 관한 자세한 내용은 로그에만 남긴다.
            log.warn("Claude request failed. status={}, requestId={}, message={}",
                    exception.statusCode(), exception.requestId().orElse(null), exception.getMessage());
            throw new IllegalStateException(
                    "Claude request failed. status=%d".formatted(exception.statusCode()), exception);
        } catch (AnthropicException exception) {
            log.warn("Claude request failed. message={}", exception.getMessage());
            throw new IllegalStateException("Claude request failed.", exception);
        }
    }

    private StructuredMessageCreateParams<Recommendation> createParams(PackingRecommendationRequest request) {
        return MessageCreateParams.builder()
                .model(model)
                .maxTokens(maxTokens)
                .system(INSTRUCTIONS)
                .addUserMessage(toJson(request))
                // 안전 검사에 잘못 걸려 거절되면 Claude 쪽에서 다른 모델로 다시 답하게 한다.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                // 답을 Recommendation 모양의 JSON으로만 받는다.
                .outputConfig(Recommendation.class, effort)
                .build();
    }

    /** 끝까지 정상으로 만든 답만 쓴다. 중간에 끊긴 답은 JSON이 잘려 있을 수 있다. */
    private Recommendation readRecommendation(StructuredMessage<Recommendation> message) {
        BetaStopReason stopReason = message.stopReason().orElse(null);
        if (!BetaStopReason.END_TURN.equals(stopReason)) {
            throw new IllegalStateException("Claude did not finish the answer. stopReason=" + stopReason);
        }
        return message.content().stream()
                .flatMap(block -> block.text().stream())
                .reduce((earlier, last) -> last)
                .orElseThrow(() -> new IllegalStateException("Claude response did not contain text."))
                .text();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Failed to serialize AI request value.", exception);
        }
    }

    /** Claude가 채울 항목. */
    record Recommendation(
            String summary,
            List<String> essentials
    ) {
    }
}
