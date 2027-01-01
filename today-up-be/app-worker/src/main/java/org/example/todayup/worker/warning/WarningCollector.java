package org.example.todayup.worker.warning;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.example.todayup.warning.domain.WarningChangeType;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.warning.CurrentWarningApiCaller;
import org.example.todayup.worker.kma.warning.KmaWarningResponseException;
import org.example.todayup.worker.kma.warning.dto.WarningApiRequest;
import org.example.todayup.worker.kma.warning.dto.WarningItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/** 기상청 특보현황을 받아 저장한다. 몇 번 요청해도 실패하면 저장된 특보를 그대로 두고 다음 차례를 기다린다. */
@Service
public class WarningCollector {

    private static final Logger log = LoggerFactory.getLogger(WarningCollector.class);
    private static final int MAX_ATTEMPTS = 3;

    private final CurrentWarningApiCaller apiCaller;
    private final KmaApiProperties properties;
    private final WarningStore store;
    private final MeterRegistry meterRegistry;
    private final Duration retryDelay;
    private volatile LocalDateTime lastSuccessAt;

    public WarningCollector(
            CurrentWarningApiCaller apiCaller,
            KmaApiProperties properties,
            WarningStore store,
            MeterRegistry meterRegistry,
            @Value("${today-up.worker.warning.retry-delay}") Duration retryDelay
    ) {
        this.apiCaller = apiCaller;
        this.properties = properties;
        this.store = store;
        this.meterRegistry = meterRegistry;
        this.retryDelay = retryDelay;
        Gauge.builder("kma.warning.last.success.age", this, WarningCollector::secondsSinceLastSuccess)
                .description("특보현황을 마지막으로 제대로 받은 뒤 지난 시간. 켜진 뒤 한 번도 못 받았으면 NaN")
                .baseUnit("seconds")
                .register(meterRegistry);
    }

    public void collect() {
        try {
            Received received = callWithRetry();
            List<Warning> warnings = WarningMapper.toLandWarnings(received.items());
            Map<WarningChangeType, Integer> changes = store.replaceWith(warnings, received.requestedAt());
            lastSuccessAt = received.requestedAt();
            count("success");
            changes.forEach((type, amount) ->
                    meterRegistry.counter("kma.warning.changes", "type", type.name()).increment(amount));
            if (!changes.isEmpty()) {
                log.info("KMA land warnings changed. total={}, changes={}", warnings.size(), changes);
            }
        } catch (RuntimeException exception) {
            count("failure");
            log.error("Failed to collect KMA warnings. Stored warnings are kept. lastSuccessAt={}, reason={}",
                    lastSuccessAt, exception.getMessage());
        }
    }

    // 기상청이 가끔 응답하지 않는다. 다음 차례까지 기다리면 특보가 오래돼 화면에서 사라지므로 곧바로 다시 요청한다.
    private Received callWithRetry() {
        for (int attempt = 1; ; attempt++) {
            // 성공한 요청을 시작한 시각을 쓴다. 그 뒤에 나온 발표는 이번 현황에 없을 수 있다.
            LocalDateTime requestedAt = LocalDateTime.now().withNano(0);
            try {
                return new Received(
                        apiCaller.call(WarningApiRequest.currentWarnings(properties.key())), requestedAt);
            } catch (RestClientException | KmaWarningResponseException exception) {
                if (attempt == MAX_ATTEMPTS) {
                    throw exception;
                }
                log.warn("KMA warning request failed. attempt={}/{}, reason={}",
                        attempt, MAX_ATTEMPTS, exception.getMessage());
                waitBeforeRetry(exception);
            }
        }
    }

    private void waitBeforeRetry(RuntimeException failure) {
        try {
            Thread.sleep(retryDelay);
        } catch (InterruptedException interrupted) {
            // 서버가 꺼지는 중이다. 더 요청하지 않고 끝낸다.
            Thread.currentThread().interrupt();
            throw failure;
        }
    }

    private void count(String result) {
        meterRegistry.counter("kma.warning.collections", "result", result).increment();
    }

    private double secondsSinceLastSuccess() {
        LocalDateTime last = lastSuccessAt;
        return last == null ? Double.NaN : Duration.between(last, LocalDateTime.now()).toSeconds();
    }

    private record Received(List<WarningItem> items, LocalDateTime requestedAt) {
    }
}
