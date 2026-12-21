package org.example.todayup.worker.warning;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.warning.WarningRegionApiCaller;
import org.example.todayup.worker.kma.warning.dto.WarningApiRequest;
import org.example.todayup.worker.kma.warning.dto.WarningRegionItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 코스에 연결한 구역 번호가 아직 쓰이는지 확인한다.
 * 기상청이 구역을 나누거나 번호를 바꾸면 그 코스에는 특보가 조용히 안 나오게 되므로, 로그와 지표로 드러낸다.
 */
@Service
public class WarningRegionChecker {

    private static final Logger log = LoggerFactory.getLogger(WarningRegionChecker.class);
    private static final DateTimeFormatter KMA_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    private final WarningRegionApiCaller apiCaller;
    private final KmaApiProperties properties;
    private final WarningStore store;
    private final AtomicInteger outdatedRegions;

    public WarningRegionChecker(
            WarningRegionApiCaller apiCaller,
            KmaApiProperties properties,
            WarningStore store,
            MeterRegistry meterRegistry
    ) {
        this.apiCaller = apiCaller;
        this.properties = properties;
        this.store = store;
        this.outdatedRegions = meterRegistry.gauge("kma.warning.outdated.regions", new AtomicInteger());
    }

    public void check() {
        try {
            List<String> outdated = findOutdated(
                    store.findLinkedRegionIds(),
                    apiCaller.call(WarningApiRequest.regions(properties.key())),
                    LocalDateTime.now());
            outdatedRegions.set(outdated.size());
            if (outdated.isEmpty()) {
                log.info("All linked KMA warning regions are in use.");
            } else {
                log.error("KMA warning regions changed. Run tools/build_course_warning_regions.py. outdated={}", outdated);
            }
        } catch (RuntimeException exception) {
            log.warn("Failed to check KMA warning regions. reason={}", exception.getMessage());
        }
    }

    /** 유효 기간이 지났거나, 더 작은 구역으로 나뉘어 특보가 더는 직접 나오지 않는 번호. */
    static List<String> findOutdated(List<String> linkedIds, List<WarningRegionItem> regions, LocalDateTime now) {
        String time = now.format(KMA_TIME);
        List<WarningRegionItem> active = regions.stream()
                .filter(region -> region.validFrom().compareTo(time) <= 0 && region.validTo().compareTo(time) > 0)
                .toList();
        if (active.isEmpty()) {
            throw new IllegalStateException("KMA returned no active region");
        }
        Set<String> activeIds = active.stream().map(WarningRegionItem::regionId).collect(Collectors.toSet());
        Set<String> dividedIds = active.stream().map(WarningRegionItem::parentId).collect(Collectors.toSet());
        return linkedIds.stream()
                .filter(id -> !activeIds.contains(id) || dividedIds.contains(id))
                .toList();
    }
}
