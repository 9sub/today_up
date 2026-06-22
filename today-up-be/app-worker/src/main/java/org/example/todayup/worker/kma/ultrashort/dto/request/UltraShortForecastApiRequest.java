package org.example.todayup.worker.kma.ultrashort.dto.request;

import org.example.todayup.worker.kma.common.ApiRequest;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;

public record UltraShortForecastApiRequest (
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
        queryString.add("authKey="+ encodedServiceKey);
        queryString.add("pageNo=" + pageNo);
        queryString.add("numOfRows=" + numOfRows);
        queryString.add("dataType=" + dataType);
        queryString.add("base_date=" + baseDate);
        queryString.add("base_time=" + baseTime);
        queryString.add("nx=" + nx);
        queryString.add("ny=" + ny);

        return queryString.toString();
    }

    public String tmfc() {
        return baseDate + baseTime;
    }
}
