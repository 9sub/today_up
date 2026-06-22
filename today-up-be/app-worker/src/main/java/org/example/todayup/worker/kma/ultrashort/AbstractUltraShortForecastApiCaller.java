package org.example.todayup.worker.kma.ultrashort;

import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;

import org.example.todayup.worker.kma.common.ApiRequest;
import org.example.todayup.worker.kma.ultrashort.dto.request.UltraShortForecastApiRequest;
import org.example.todayup.worker.kma.ultrashort.dto.response.UltraShortForecastItem;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public abstract class AbstractUltraShortForecastApiCaller extends AbstractKmaApiCaller<UltraShortForecastItem> {

    private static final int DFS_GRID_WIDTH = 149;
    private static final double MISSING_VALUE = -99.0;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("-?\\d+(?:\\.\\d+)?");
    private static final DateTimeFormatter BASE_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter BASE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HHmm");
    private static final List<String> ULTRA_SHORT_CATEGORIES = List.of("T1H", "RN1", "SKY", "REH", "PTY", "VEC", "WSD");

    protected AbstractUltraShortForecastApiCaller(RestClient restClient) {
        super(restClient);
    }

    @Override
    public <T extends ApiRequest> List<UltraShortForecastItem> call(T request){
        if (!(request instanceof UltraShortForecastApiRequest ultraShortRequest)) {
            throw new IllegalArgumentException("UltraShortForecastApiRequest is required.");
        }

        LocalDate baseDate = LocalDate.parse(ultraShortRequest.baseDate(), BASE_DATE_FORMATTER);
        LocalTime baseTime = LocalTime.parse(ultraShortRequest.baseTime(), BASE_TIME_FORMATTER);
        LocalDateTime forecastDateTime = LocalDateTime.of(baseDate, baseTime).plusHours(1);
        List<UltraShortForecastItem> items = new ArrayList<>();

        for (String category : ULTRA_SHORT_CATEGORIES) {
            String response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(getApiPath())
                            .query(ultraShortRequest.queryString())
                            .queryParam("vars", category)
                            .build()
                    )
                    .retrieve()
                    .body(String.class);

            String value = extractGridValue(response, ultraShortRequest.nx(), ultraShortRequest.ny());
            if (value == null) {
                continue;
            }

            items.add(new UltraShortForecastItem(
                    ultraShortRequest.baseDate(),
                    ultraShortRequest.baseTime(),
                    category,
                    forecastDateTime.toLocalDate(),
                    forecastDateTime.toLocalTime(),
                    value,
                    String.valueOf(ultraShortRequest.nx()),
                    String.valueOf(ultraShortRequest.ny())
            ));
        }

        return items;
    }

    private String extractGridValue(String response, int nx, int ny) {
        if (response == null || response.isBlank()) {
            return null;
        }

        int targetIndex = ((ny - 1) * DFS_GRID_WIDTH) + (nx - 1);
        Matcher matcher = NUMBER_PATTERN.matcher(response);
        int index = 0;

        while (matcher.find()) {
            if (index == targetIndex) {
                double value = Double.parseDouble(matcher.group());
                if (Double.compare(value, MISSING_VALUE) == 0) {
                    return null;
                }
                return matcher.group();
            }
            index++;
        }

        return null;
    }
}
