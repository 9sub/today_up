package org.example.todayup.worker.kma.midterm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermForecastResponse;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermLandForecastItem;
import org.springframework.web.client.RestClient;

public class MidtermLandForecastApiCaller extends AbstractMidtermForecastApiCaller<MidtermLandForecastItem> {

    public MidtermLandForecastApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient, objectMapper, new TypeReference<MidtermForecastResponse<MidtermLandForecastItem>>() {
        }, "land");
    }

    @Override
    protected String getApiPath() {
        return "/api/typ02/openApi/MidFcstInfoService/getMidLandFcst";
    }
}
