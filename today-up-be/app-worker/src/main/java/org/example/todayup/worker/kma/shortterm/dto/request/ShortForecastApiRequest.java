package org.example.todayup.worker.kma.shortterm.dto.request;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;
import org.example.todayup.worker.kma.common.ApiRequest;

public record ShortForecastApiRequest(
        String serviceKey,
        int pageNo,
        int numOfRows,
        String dataType,
        String baseDate,
        String baseTime,
        int nx,
        int ny
) implements ApiRequest {

    @Override
    public String queryString() {
        String encodedServiceKey = URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        StringJoiner queryString = new StringJoiner("&");
        queryString.add("authKey=" + encodedServiceKey);
        queryString.add("pageNo=" + pageNo);
        queryString.add("numOfRows=" + numOfRows);
        queryString.add("dataType=" + dataType);
        queryString.add("base_date=" + baseDate);
        queryString.add("base_time=" + baseTime);
        queryString.add("nx=" + nx);
        queryString.add("ny=" + ny);
        return queryString.toString();
    }
}
