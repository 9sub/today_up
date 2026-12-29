package org.example.todayup.worker.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.example.todayup.ai.PackingForecastSnapshot;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ClaudePackingRecommendationClientTest {

    private static final String RECOMMENDATION_JSON = """
            {"summary":"가볍게 준비하세요.","essentials":["물"],"optionalItems":[],"cautionItems":["미끄럼 주의"]}
            """;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger requestCount = new AtomicInteger();
    private final AtomicReference<Headers> requestHeaders = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private long responseDelayMillis;
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void generateReadsRecommendationFromClaudeAnswer() throws IOException {
        startServer(200, message("end_turn", RECOMMENDATION_JSON));

        Optional<PackingRecommendationResponse> response = createClient("test-key", 0).generate(createRequest());

        assertThat(response).contains(new PackingRecommendationResponse(
                "가볍게 준비하세요.", List.of("물"), List.of(), List.of("미끄럼 주의"), "AI"));
    }

    @Test
    void generateSendsModelEffortSchemaAndForecast() throws IOException {
        startServer(200, message("end_turn", RECOMMENDATION_JSON));

        createClient("test-key", 0).generate(createRequest());

        assertThat(requestHeaders.get().getFirst("Authorization")).isEqualTo("Bearer test-key");
        JsonNode body = objectMapper.readTree(requestBody.get());
        assertThat(body.path("model").asText()).isEqualTo("claude-opus-5-6");
        assertThat(body.path("max_tokens").asInt()).isEqualTo(8000);
        assertThat(body.path("fallbacks").asText()).isEqualTo("default");
        assertThat(body.path("output_config").path("effort").asText()).isEqualTo("low");
        JsonNode schema = body.path("output_config").path("format").path("schema");
        assertThat(schema.path("required")).extracting(JsonNode::asText)
                .containsExactlyInAnyOrder("summary", "essentials", "optionalItems", "cautionItems");
        assertThat(body.path("messages").toString()).contains("북한산", "2026-06-25T09:00:00");
    }

    @Test
    void generateRejectsUnfinishedAnswer() throws IOException {
        for (String stopReason : List.of("max_tokens", "refusal", "schema_enforcement_failed")) {
            startServer(200, message(stopReason, "{\"summary\":\"가볍"));

            assertThatThrownBy(() -> createClient("test-key", 0).generate(createRequest()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(stopReason);
            tearDown();
        }
    }

    @Test
    void generateHidesApiErrorDetailFromExceptionMessage() throws IOException {
        startServer(400, """
                {"type":"error","error":{"type":"invalid_request_error","message":"Your credit balance is too low"}}
                """);

        assertThatThrownBy(() -> createClient("test-key", 0).generate(createRequest()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Claude request failed. status=400");
    }

    @Test
    void generateRetriesOnceWhenClaudeIsOverloaded() throws IOException {
        startServer(529, """
                {"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}
                """);

        assertThatThrownBy(() -> createClient("test-key", 1).generate(createRequest()))
                .hasMessage("Claude request failed. status=529");
        assertThat(requestCount).hasValue(2);
    }

    @Test
    void generateStopsWaitingAfterTimeout() throws IOException {
        responseDelayMillis = 3000;
        startServer(200, message("end_turn", RECOMMENDATION_JSON));

        assertThatThrownBy(() -> createClient("test-key", 0).generate(createRequest()))
                .hasMessage("Claude request failed.");
    }

    @Test
    void generateSkipsCallWithoutApiKey() throws IOException {
        startServer(200, message("end_turn", RECOMMENDATION_JSON));

        assertThat(createClient("", 0).generate(createRequest())).isEmpty();
        assertThat(requestCount).hasValue(0);
    }

    private String message(String stopReason, String text) throws IOException {
        return objectMapper.writeValueAsString(Map.of(
                "id", "msg_test",
                "type", "message",
                "role", "assistant",
                "model", "claude-opus-5-6",
                "content", List.of(
                        Map.of("type", "thinking", "thinking", "", "signature", "test"),
                        Map.of("type", "text", "text", text)
                ),
                "stop_reason", stopReason,
                "usage", Map.of("input_tokens", 1, "output_tokens", 1)
        ));
    }

    private void startServer(int status, String body) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/messages", exchange -> send(exchange, status, body));
        server.start();
    }

    private void send(HttpExchange exchange, int status, String body) throws IOException {
        requestCount.incrementAndGet();
        requestHeaders.set(exchange.getRequestHeaders());
        requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        try {
            Thread.sleep(responseDelayMillis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }

    private ClaudePackingRecommendationClient createClient(String apiKey, int maxRetries) {
        return new ClaudePackingRecommendationClient(
                apiKey,
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "claude-opus-5-6",
                "low",
                8000,
                Duration.ofSeconds(1),
                Duration.ofSeconds(2),
                maxRetries
        );
    }

    private PackingRecommendationRequest createRequest() {
        PackingForecastSnapshot snapshot = new PackingForecastSnapshot(
                "출발",
                LocalDateTime.of(2026, 6, 25, 9, 0),
                "등산",
                22.0,
                23.0,
                "0mm",
                "NONE",
                "맑음",
                2.0,
                40.0
        );
        return new PackingRecommendationRequest(
                1L,
                "북한산",
                "백운대 코스",
                836,
                5.0,
                3.0,
                LocalDateTime.of(2026, 6, 25, 9, 0),
                snapshot,
                snapshot,
                snapshot
        );
    }
}
