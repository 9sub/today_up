package org.example.todayup.worker.kma.common;

import java.util.List;

public interface KmaApiCaller<R> {

    <T extends ApiRequest> List<R> call(T request)
 ;
}
