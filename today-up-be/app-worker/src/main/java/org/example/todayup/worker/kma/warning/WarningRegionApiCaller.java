package org.example.todayup.worker.kma.warning;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.todayup.worker.kma.warning.dto.WarningRegionItem;
import org.springframework.web.client.RestClient;

public class WarningRegionApiCaller extends AbstractWarningApiCaller<WarningRegionItem> {

    public WarningRegionApiCaller(RestClient restClient, ObjectMapper objectMapper) {
        super(restClient, objectMapper, WarningRegionItem.class);
    }

    @Override
    protected String getApiPath() {
        return "/api/typ01/url/wrn_reg.php";
    }
}
