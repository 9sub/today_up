package org.example.todayup.worker.kma.midterm.dto.request;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;
import org.example.todayup.worker.kma.common.ApiRequest;

public record MidtermForecastApiRequest(
        String serviceKey,
        int pageNo,
        int numOfRows,
        String dataType,
        String regId,
        String tmFc
) implements ApiRequest {

    @Override
    public String queryString() {
        String encodedServiceKey = URLEncoder.encode(serviceKey, StandardCharsets.UTF_8);
        StringJoiner queryString = new StringJoiner("&");
        queryString.add("authKey=" + encodedServiceKey);
        queryString.add("pageNo=" + pageNo);
        queryString.add("numOfRows=" + numOfRows);
        queryString.add("dataType=" + dataType);
        queryString.add("regId=" + regId);
        queryString.add("tmFc=" + tmFc);
        return queryString.toString();
    }
}
