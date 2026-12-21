package org.example.todayup.worker.warning;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.worker.kma.warning.dto.WarningRegionItem;
import org.junit.jupiter.api.Test;

class WarningRegionCheckerTest {

    @Test
    void findsExpiredDividedAndUnknownRegions() {
        List<WarningRegionItem> regions = List.of(
                new WarningRegionItem("L0000001", "L0000000", "200507010000", "210012310000"),
                new WarningRegionItem("L0000002", "L0000000", "200507010000", "202611250900"),
                new WarningRegionItem("L0000003", "L0000000", "200507010000", "210012310000"),
                new WarningRegionItem("L0000004", "L0000003", "202605311330", "210012310000"),
                new WarningRegionItem("L0000005", "L0000001", "202701010000", "210012310000"));

        assertThat(WarningRegionChecker.findOutdated(
                List.of("L0000001", "L0000002", "L0000003", "L0000004", "L0000009"),
                regions,
                LocalDateTime.of(2026, 12, 21, 12, 0)
        )).containsExactly("L0000002", "L0000003", "L0000009");
    }
}
