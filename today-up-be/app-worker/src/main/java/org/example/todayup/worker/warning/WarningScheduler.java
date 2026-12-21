package org.example.todayup.worker.warning;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 켜지자마자 한 번 돌고, 앞의 실행이 끝난 뒤 정해진 시간이 지나면 다시 돈다. */
@Component
@Profile("!test")
public class WarningScheduler {

    private final WarningCollector collector;
    private final WarningRegionChecker regionChecker;

    public WarningScheduler(WarningCollector collector, WarningRegionChecker regionChecker) {
        this.collector = collector;
        this.regionChecker = regionChecker;
    }

    @Scheduled(fixedDelayString = "${today-up.worker.warning.collect-interval}")
    public void collect() {
        collector.collect();
    }

    @Scheduled(fixedDelayString = "${today-up.worker.warning.region-check-interval}")
    public void checkRegions() {
        regionChecker.check();
    }
}
