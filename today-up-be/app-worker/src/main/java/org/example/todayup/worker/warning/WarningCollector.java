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
import org.example.todayup.worker.kma.warning.dto.WarningApiRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 기상청 특보현황을 한 번 받아 저장한다. 실패하면 저장된 특보를 그대로 두고 다음 차례를 기다린다. */
@Service
public class WarningCollector {

    private static final Logger log = LoggerFactory.getLogger(WarningCollector.class);

    private final CurrentWarningApiCaller apiCaller;
    private final KmaApiProperties properties;
    private final WarningStore store;
    private final MeterRegistry meterRegistry;
    private volatile LocalDateTime lastSuccessAt;

    public WarningCollector(
            CurrentWarningApiCaller apiCaller,
            KmaApiProperties properties,
            WarningStore store,
            MeterRegistry meterRegistry
    ) {
        this.apiCaller = apiCaller;
        this.properties = properties;
        this.store = store;
        this.meterRegistry = meterRegistry;
        Gauge.builder("kma.warning.last.success.age", this, WarningCollector::secondsSinceLastSuccess)
                .description("특보현황을 마지막으로 제대로 받은 뒤 지난 시간. 켜진 뒤 한 번도 못 받았으면 NaN")
                .baseUnit("seconds")
                .register(meterRegistry);
    }

    public void collect() {
        // 받기 시작한 시각을 쓴다. 그 뒤에 나온 발표는 이번 현황에 없을 수 있다.
        LocalDateTime collectedAt = LocalDateTime.now().withNano(0);
        try {
            List<Warning> warnings = WarningMapper.toLandWarnings(
                    apiCaller.call(WarningApiRequest.currentWarnings(properties.key())));
            Map<WarningChangeType, Integer> changes = store.replaceWith(warnings, collectedAt);
            lastSuccessAt = collectedAt;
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

    private void count(String result) {
        meterRegistry.counter("kma.warning.collections", "result", result).increment();
    }

    private double secondsSinceLastSuccess() {
        LocalDateTime last = lastSuccessAt;
        return last == null ? Double.NaN : Duration.between(last, LocalDateTime.now()).toSeconds();
    }
}
