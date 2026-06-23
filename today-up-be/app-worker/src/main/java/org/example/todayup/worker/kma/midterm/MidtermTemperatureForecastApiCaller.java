package org.example.todayup.worker.kma.midterm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermForecastResponse;
import org.example.todayup.worker.kma.midterm.dto.response.MidtermTemperatureForecastItem;
import org.springframework.web.client.RestClient;

public class MidtermTemperatureForecastApiCaller extends AbstractMidtermForecastApiCaller<MidtermTemperatureForecastItem> {

    public MidtermTemperatureForecastApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient, objectMapper, new TypeReference<MidtermForecastResponse<MidtermTemperatureForecastItem>>() {
        }, "temperature");
    }

    @Override
    protected String getApiPath() {
        return "/api/typ02/openApi/MidFcstInfoService/getMidTa";
    }
}
