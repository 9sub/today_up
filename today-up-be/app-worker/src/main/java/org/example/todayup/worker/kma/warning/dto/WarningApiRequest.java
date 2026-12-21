package org.example.todayup.worker.kma.warning.dto;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.example.todayup.worker.kma.common.ApiRequest;

public record WarningApiRequest(String serviceKey, String parameters) implements ApiRequest {

    /** 지금 내려진 특보 전체. fe=f는 발표 기준이라 예비특보도 들어 있고, disp=1은 JSON이다. */
    public static WarningApiRequest currentWarnings(String serviceKey) {
        return new WarningApiRequest(serviceKey, "fe=f&tm=&disp=1&help=0");
    }

    /** 특보구역 목록 전체. 예전 구역도 유효 기간과 함께 들어 있고, 이 주소는 disp=3이 JSON이다. */
    public static WarningApiRequest regions(String serviceKey) {
        return new WarningApiRequest(serviceKey, "tmfc=0&disp=3&help=0");
    }

    @Override
    public String queryString() {
        return parameters + "&authKey=" + URLEncoder.encode(serviceKey == null ? "" : serviceKey, StandardCharsets.UTF_8);
    }
}
