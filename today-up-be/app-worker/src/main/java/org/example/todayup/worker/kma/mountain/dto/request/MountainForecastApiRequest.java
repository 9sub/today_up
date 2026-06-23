package org.example.todayup.worker.kma.mountain.dto.request;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;
import org.example.todayup.worker.kma.common.ApiRequest;

public record MountainForecastApiRequest(
        String serviceKey,
        int mountainNum,
        String baseDate,
        String baseTime
) implements ApiRequest {

    @Override
    public String queryString() {
        String encodedServiceKey = URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        StringJoiner queryString = new StringJoiner("&");
        queryString.add("authKey=" + encodedServiceKey);
        queryString.add("mountainNum=" + mountainNum);
        queryString.add("base_date=" + baseDate);
        queryString.add("base_time=" + baseTime);
        return queryString.toString();
    }
}
