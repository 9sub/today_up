package org.example.todayup.worker.kma.shortterm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.example.todayup.worker.kma.shortterm.dto.request.ShortForecastApiRequest;
import org.example.todayup.worker.kma.shortterm.dto.response.ShortForecastItem;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ShortForecastApiCallerTest {

    @Test
    void callReturnsItemsWhenKmaReturnsSuccessfulJson() {
        RestClient.Builder restClientBuilder = RestClient.builder()
                .baseUrl("https://kma.example.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        ShortForecastApiCaller apiCaller = new ShortForecastApiCaller(
                restClientBuilder.build(),
                new ObjectMapper().registerModule(new JavaTimeModule())
        );
        ShortForecastApiRequest request = request();

        server.expect(once(), requestTo("https://kma.example.test/api/typ02/openApi/VilageFcstInfoService_2.0/getVilageFcst?" + request.queryString()))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(successBody(), MediaType.APPLICATION_JSON));

        List<ShortForecastItem> items = apiCaller.call(request);

        assertThat(items).hasSize(2);
        assertThat(items.getFirst().category()).isEqualTo("TMP");
        assertThat(items.getFirst().forecastDate()).isEqualTo(LocalDate.of(2026, 6, 22));
        assertThat(items.getFirst().forecastTime()).isEqualTo(LocalTime.of(15, 0));
        server.verify();
    }

    @Test
    void callReturnsEmptyListWhenKmaReturnsNonJsonBody() {
        RestClient.Builder restClientBuilder = RestClient.builder()
                .baseUrl("https://kma.example.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
        ShortForecastApiCaller apiCaller = new ShortForecastApiCaller(
                restClientBuilder.build(),
                new ObjectMapper().registerModule(new JavaTimeModule())
        );
        ShortForecastApiRequest request = request();

        server.expect(once(), requestTo("https://kma.example.test/api/typ02/openApi/VilageFcstInfoService_2.0/getVilageFcst?" + request.queryString()))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("<html>api error</html>", MediaType.TEXT_HTML));

        List<ShortForecastItem> items = apiCaller.call(request);

        assertThat(items).isEmpty();
        server.verify();
    }

    private ShortForecastApiRequest request() {
        return new ShortForecastApiRequest(
                "test-key",
                1,
                1000,
                "JSON",
                "20260622",
                "1400",
                60,
                127
        );
    }

    private String successBody() {
        return """
                {
                  "response": {
                    "header": {
                      "resultCode": "00",
                      "resultMsg": "NORMAL_SERVICE"
                    },
                    "body": {
                      "items": {
                        "item": [
                          {
                            "category": "TMP",
                            "fcstDate": "20260622",
                            "fcstTime": "1500",
                            "fcstValue": "24"
                          },
                          {
                            "category": "SKY",
                            "fcstDate": "20260622",
                            "fcstTime": "1500",
                            "fcstValue": "1"
                          }
                        ]
                      }
                    }
                  }
                }
                """;
    }
}
