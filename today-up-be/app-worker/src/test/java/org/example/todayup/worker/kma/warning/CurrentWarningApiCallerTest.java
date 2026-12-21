package org.example.todayup.worker.kma.warning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.example.todayup.worker.kma.warning.dto.WarningApiRequest;
import org.example.todayup.worker.kma.warning.dto.WarningItem;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CurrentWarningApiCallerTest {

    private static final String REAL_BODY = read("kma/warning/wrn_now_data_202612171800.json");

    @Test
    void readsRealResponse() {
        assertThat(call(HttpStatus.OK, REAL_BODY)).hasSize(28);
    }

    @Test
    void emptyListMeansNoWarning() {
        assertThat(call(HttpStatus.OK, "[]")).isEmpty();
    }

    @Test
    void failsWhenResponseIsCutInTheMiddle() {
        String cut = REAL_BODY.substring(0, REAL_BODY.length() / 2);

        assertThatThrownBy(() -> call(HttpStatus.OK, cut)).isInstanceOf(KmaWarningResponseException.class);
    }

    @Test
    void failsWhenKeyIsRejected() {
        String body = "{\"result\":{\"status\":401,\"message\":\"유효한 인증키가 아닙니다.\"}}";

        assertThatThrownBy(() -> call(HttpStatus.UNAUTHORIZED, body))
                .isInstanceOf(KmaWarningResponseException.class)
                .hasMessageContaining("401");
        // 상태 코드가 200이어도 목록이 아니면 믿지 않는다.
        assertThatThrownBy(() -> call(HttpStatus.OK, body)).isInstanceOf(KmaWarningResponseException.class);
    }

    private static List<WarningItem> call(HttpStatus status, String body) {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://kma.example.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://kma.example.test/api/typ01/url/wrn_now_data.php"
                        + "?fe=f&tm=&disp=1&help=0&authKey=test-key"))
                .andRespond(withStatus(status)
                        .contentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8))
                        .body(body.getBytes(StandardCharsets.UTF_8)));
        return new CurrentWarningApiCaller(builder.build(), new ObjectMapper())
                .call(WarningApiRequest.currentWarnings("test-key"));
    }

    private static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
