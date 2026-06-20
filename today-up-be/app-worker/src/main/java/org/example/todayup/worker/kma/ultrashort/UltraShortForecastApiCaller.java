package org.example.todayup.worker.kma.ultrashort;

import org.springframework.web.client.RestClient;

public class UltraShortForecastApiCaller extends AbstractUltraShortForecastApiCaller {

    public UltraShortForecastApiCaller(RestClient restClient) {
        super(restClient);
    }

    @Override
    protected String getApiPath() {
        return "/api/typ02/openApi/VilageFcstInfoService_2.0/getUltraSrtFcst";
    }

}
