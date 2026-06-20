package org.example.todayup.worker.kma.ultrashort;

import org.example.todayup.worker.kma.common.AbstractKmaApiCaller;

import org.example.todayup.worker.kma.common.ApiRequest;
import org.example.todayup.worker.kma.ultrashort.dto.response.*;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

import org.slf4j.Logger;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public abstract class AbstractUltraShortForecastApiCaller extends AbstractKmaApiCaller<UltraShortForecastItem> {

    private static final Logger log = LoggerFactory.getLogger(AbstractUltraShortForecastApiCaller.class);

    protected AbstractUltraShortForecastApiCaller(RestClient restClient) {
        super(restClient);
    }

    @Override
    public <T extends ApiRequest> List<UltraShortForecastItem> call(T request){
        UltraShortForecastApiResponse response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(getApiPath())
                        .query(request.queryString())
                        .build()
                )
                .retrieve()
                .body(UltraShortForecastApiResponse.class);

        if(Objects.isNull(response)){
            throw new IllegalArgumentException("response is null");
        }

        UltraShortForecastHeader header = response.getHeader();

        if(header == null){
            throw new IllegalArgumentException("header is null");
        }

        if(!"00".equals(header.resultCode())){
            log.warn(
                    "KMA ultra short forecast request failed. resultCode={}, resultMsg={}",
                    header.resultCode(),
                    header.resultMsg()
            );
            throw new IllegalArgumentException(
                    "KMA ultra short forecast request failed. resultCode="
                            + header.resultCode()
                            + ", resultMsg="
                            + header.resultMsg()
            );
        }

        return Optional.of(response)
                .map(UltraShortForecastApiResponse::getBody)
                .map(UltraShortForecastBody::getItems)
                .orElse(List.of());
    }

}
