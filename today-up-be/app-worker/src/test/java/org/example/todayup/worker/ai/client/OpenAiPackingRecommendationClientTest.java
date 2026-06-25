package org.example.todayup.worker.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import org.example.todayup.ai.PackingForecastSnapshot;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class OpenAiPackingRecommendationClientTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void generateParsesChatCompletionJsonContent() throws IOException {
        startServer(200, """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"summary\\":\\"가볍게 준비하세요.\\",\\"essentials\\":[\\"물\\"],\\"optionalItems\\":[],\\"cautionItems\\":[],\\"source\\":\\"AI\\"}"
                      }
                    }
                  ]
                }
                """);

        OpenAiPackingRecommendationClient client = createClient("test-key");

        Optional<PackingRecommendationResponse> response = client.generate(createRequest());

        assertThat(response).isPresent();
        assertThat(response.get().summary()).isEqualTo("가볍게 준비하세요.");
        assertThat(response.get().essentials()).containsExactly("물");
        assertThat(response.get().source()).isEqualTo("AI");
    }

    @Test
    void generateThrowsHelpfulExceptionForOpenAiErrorResponse() throws IOException {
        startServer(401, """
                {
                  "error": {
                    "message": "bad key"
                  }
                }
                """);

        OpenAiPackingRecommendationClient client = createClient("test-key");

        assertThatThrownBy(() -> client.generate(createRequest()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OpenAI request failed")
                .hasMessageContaining("401")
                .hasMessageContaining("bad key");
    }

    private void startServer(int status, String body) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> send(exchange, status, body));
        server.start();
    }

    private void send(HttpExchange exchange, int status, String body) throws IOException {
        exchange.getRequestBody().readAllBytes();
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }

    private OpenAiPackingRecommendationClient createClient(String apiKey) {
        return new OpenAiPackingRecommendationClient(
                apiKey,
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "gpt-5-nano",
                Duration.ofSeconds(1),
                Duration.ofSeconds(1),
                2000,
                "minimal"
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
                false,
                snapshot,
                snapshot,
                snapshot
        );
    }
}
