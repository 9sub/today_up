package org.example.todayup.worker.warning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.worker.kma.warning.KmaWarningResponseException;
import org.example.todayup.worker.kma.warning.dto.WarningItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class WarningMapperTest {

    @Test
    void readsOneRowAndRemovesPadding() {
        Warning warning = map(new WarningItem("L1022320", "양양군산지            ", "202612131600", "202612132100",
                "강풍  ", "주의    ", "15일 밤(21시~24시),"));

        assertThat(warning).isEqualTo(new Warning("L1022320", "양양군산지", "강풍", WarningLevel.ADVISORY,
                LocalDateTime.of(2026, 12, 13, 16, 0), LocalDateTime.of(2026, 12, 13, 21, 0), null,
                "15일 밤(21시~24시)", LocalDateTime.of(2026, 12, 15, 21, 0), LocalDateTime.of(2026, 12, 16, 0, 0)));
    }

    @Test
    void leavesOutSeaWarnings() {
        assertThat(WarningMapper.toLandWarnings(List.of(
                item("S1131100", "주의", "202612131900", "")))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "202612140259, 2026-12-14T00:00, 2026-12-14T03:00",
            "202612141759, 2026-12-14T15:00, 2026-12-14T18:00",
            "202612142359, 2026-12-14T21:00, 2026-12-15T00:00",
            "202612140558, 2026-12-14T00:00, 2026-12-14T06:00",
            "202612141158, 2026-12-14T06:00, 2026-12-14T12:00",
            "202612142358, 2026-12-14T18:00, 2026-12-15T00:00",
            "202612141458, 2026-12-14T12:00, 2026-12-14T18:00",
            "202612141800, 2026-12-14T18:00,"
    })
    void turnsPreliminaryTimeIntoRange(String effectiveAt, LocalDateTime from, LocalDateTime to) {
        Warning warning = map(item("L1022320", "예비", effectiveAt, ""));

        assertThat(warning.effectiveFrom()).isEqualTo(from);
        assertThat(warning.effectiveTo()).isEqualTo(to);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "202612171000 | 18일 늦은 오후(15시~18시), | 2026-12-18T15:00 | 2026-12-18T18:00",
            "202612171000 | 18일 늦은오후(15시~18시), | 2026-12-18T15:00 | 2026-12-18T18:00",
            "202612171000 | 18일 밤(21시~24시) , | 2026-12-18T21:00 | 2026-12-19T00:00",
            "202612311000 | 1일 오전(09시~12시), | 2027-01-01T09:00 | 2027-01-01T12:00"
    })
    void readsReleaseNotice(String announcedAt, String notice, LocalDateTime from, LocalDateTime until) {
        Warning warning = map(new WarningItem("L1022320", "양양군산지", announcedAt, announcedAt, "강풍", "주의", notice));

        assertThat(warning.releaseFrom()).isEqualTo(from);
        assertThat(warning.releaseUntil()).isEqualTo(until);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "추후 발표", "18일 오후", "31일 밤(21시~24시),", "18일 밤(25시~30시),"})
    void unreadableReleaseNoticeMeansNoNotice(String notice) {
        Warning warning = map(new WarningItem("L1022320", "양양군산지", "202611171000", "202611171000", "강풍", "주의", notice));

        assertThat(warning.releaseUntil()).isNull();
    }

    @Test
    void rejectsWholeResponseWhenOneRowIsUnreadable() {
        WarningItem good = item("L1022320", "주의", "202612131900", "");

        for (WarningItem bad : List.of(
                item("L1022320", "특별", "202612131900", ""),
                item("L1022320", "주의", "20261213", ""),
                item("", "주의", "202612131900", ""),
                new WarningItem("L1022320", "양양군산지", "202612131600", "202612131900", null, "주의", ""))) {
            assertThatThrownBy(() -> WarningMapper.toLandWarnings(List.of(good, bad)))
                    .isInstanceOf(KmaWarningResponseException.class);
        }
    }

    private static WarningItem item(String regionId, String level, String effectiveAt, String notice) {
        return new WarningItem(regionId, "양양군산지", "202612131600", effectiveAt, "강풍", level, notice);
    }

    private static Warning map(WarningItem item) {
        return WarningMapper.toLandWarnings(List.of(item)).getFirst();
    }
}
