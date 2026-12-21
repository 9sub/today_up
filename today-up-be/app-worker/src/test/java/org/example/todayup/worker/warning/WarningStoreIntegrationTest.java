package org.example.todayup.worker.warning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.example.todayup.warning.domain.WarningChangeType.CHANGED;
import static org.example.todayup.warning.domain.WarningChangeType.ISSUED;
import static org.example.todayup.warning.domain.WarningChangeType.RELEASED;
import static org.example.todayup.warning.domain.WarningChangeType.REPLACED;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.warning.entity.CurrentWarningEntity;
import org.example.todayup.worker.kma.warning.dto.WarningItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class WarningStoreIntegrationTest {

    private static final LocalDateTime NOON = LocalDateTime.of(2026, 12, 17, 12, 0);

    // 워커는 표를 만들지 않으므로, api가 쓰는 엔티티로 실제와 같은 표를 만든다.
    @TestConfiguration
    @EntityScan(basePackageClasses = CurrentWarningEntity.class)
    static class WarningTables {
    }

    @Autowired
    private WarningStore store;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clear() {
        List.of("current_warning", "warning_history", "warning_collection")
                .forEach(table -> jdbcTemplate.update("DELETE FROM " + table));
    }

    @Test
    void replaysRealWarningsFromIssueToRelease() {
        List<Warning> evening = snapshot("202612171800");
        List<Warning> nextMorning = snapshot("202612180900");
        LocalDateTime firstMorningCheck = LocalDateTime.of(2026, 12, 18, 9, 0);

        assertThat(store.replaceWith(evening, LocalDateTime.of(2026, 12, 17, 18, 0)))
                .containsExactly(entry(ISSUED, 21));
        assertThat(store.replaceWith(nextMorning, firstMorningCheck))
                .containsExactly(entry(ISSUED, 1));
        assertThat(count("current_warning")).isEqualTo(22);

        assertThat(store.replaceWith(nextMorning, firstMorningCheck.plusMinutes(5)))
                .containsExactly(entry(RELEASED, 20));
        assertThat(jdbcTemplate.queryForList("SELECT region_name FROM current_warning ORDER BY region_name", String.class))
                .containsExactly("울릉도.독도", "흑산도.홍도");
        assertThat(count("warning_history")).isEqualTo(42);
    }

    @Test
    void sameSnapshotTwiceChangesNothing() {
        List<Warning> warnings = snapshot("202612131700");
        store.replaceWith(warnings, NOON);

        assertThat(store.replaceWith(warnings, NOON.plusMinutes(5))).isEmpty();
        assertThat(count("current_warning")).isEqualTo(warnings.size());
        assertThat(count("warning_history")).isEqualTo(warnings.size());
    }

    @Test
    void keepsWarningThatIsMissingOnlyOnce() {
        List<Warning> warnings = List.of(warning(WarningLevel.ADVISORY, NOON));
        store.replaceWith(warnings, NOON);

        assertThat(store.replaceWith(List.of(), NOON.plusMinutes(5))).isEmpty();
        assertThat(store.replaceWith(warnings, NOON.plusMinutes(10))).isEmpty();
        assertThat(store.replaceWith(List.of(), NOON.plusMinutes(15))).isEmpty();
        assertThat(count("current_warning")).isEqualTo(1);

        assertThat(store.replaceWith(List.of(), NOON.plusMinutes(20))).containsExactly(entry(RELEASED, 1));
        assertThat(count("current_warning")).isZero();
    }

    @Test
    void advisoryReplacesPreliminaryAtOnceAndThenRisesToWarning() {
        store.replaceWith(List.of(warning(WarningLevel.PRELIMINARY, NOON)), NOON);

        assertThat(store.replaceWith(List.of(warning(WarningLevel.ADVISORY, NOON.plusHours(1))), NOON.plusHours(1)))
                .containsOnly(entry(ISSUED, 1), entry(REPLACED, 1));
        assertThat(store.replaceWith(List.of(warning(WarningLevel.WARNING, NOON.plusHours(2))), NOON.plusHours(2)))
                .containsExactly(entry(CHANGED, 1));
        assertThat(jdbcTemplate.queryForList("SELECT level FROM current_warning", String.class))
                .containsExactly("WARNING");
    }

    @Test
    void keepsAdvisoryAndPreliminaryOfSameRegionTogether() {
        store.replaceWith(List.of(
                warning(WarningLevel.ADVISORY, NOON), warning(WarningLevel.PRELIMINARY, NOON)), NOON);

        assertThat(count("current_warning")).isEqualTo(2);
    }

    @Test
    void ignoresRepeatedRowsAndOlderSnapshot() {
        Warning warning = warning(WarningLevel.ADVISORY, NOON);
        store.replaceWith(List.of(warning, warning), NOON);
        assertThat(count("current_warning")).isEqualTo(1);

        store.replaceWith(List.of(), NOON.minusMinutes(1));
        store.replaceWith(List.of(), NOON.minusMinutes(1));

        assertThat(count("current_warning")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT last_success_at FROM warning_collection", LocalDateTime.class))
                .isEqualTo(NOON);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static Warning warning(WarningLevel level, LocalDateTime announcedAt) {
        return new Warning("L1022120", "속초시산지", "강풍", level, announcedAt, announcedAt, null, null, null, null);
    }

    private static List<Warning> snapshot(String time) {
        try {
            return WarningMapper.toLandWarnings(new ObjectMapper().readValue(
                    new ClassPathResource("kma/warning/wrn_now_data_" + time + ".json").getInputStream(),
                    new TypeReference<List<WarningItem>>() {
                    }));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
