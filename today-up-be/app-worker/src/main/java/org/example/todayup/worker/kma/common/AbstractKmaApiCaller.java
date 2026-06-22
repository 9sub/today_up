package org.example.todayup.worker.kma.common;

import org.springframework.web.client.RestClient;

import java.util.List;

public abstract class AbstractKmaApiCaller<R> implements  KmaApiCaller<R> {

    protected  final RestClient restClient;

    protected  AbstractKmaApiCaller(RestClient restClient) {
        this.restClient = restClient;
    }

    protected abstract String getApiPath();

    @Override
    public abstract <T extends ApiRequest> List<R> call(T request);

}
