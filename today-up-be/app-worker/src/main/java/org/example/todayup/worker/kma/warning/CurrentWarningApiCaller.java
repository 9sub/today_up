package org.example.todayup.worker.kma.warning;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.todayup.worker.kma.warning.dto.WarningItem;
import org.springframework.web.client.RestClient;

public class CurrentWarningApiCaller extends AbstractWarningApiCaller<WarningItem> {

    public CurrentWarningApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient, objectMapper, WarningItem.class);
    }

    @Override
    protected String getApiPath() {
        return "/api/typ01/url/wrn_now_data.php";
    }
}
