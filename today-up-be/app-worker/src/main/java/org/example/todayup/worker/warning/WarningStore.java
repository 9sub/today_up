package org.example.todayup.worker.warning;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.todayup.warning.domain.WarningChangeType;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.warning.entity.WarningCollectionEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 새로 받은 특보현황을 저장된 특보와 비교해 맞추고, 달라진 것을 기록으로 남긴다. */
@Repository
public class WarningStore {

    // 한 번 빠진 것만으로 지우지 않는다. 기상청 쪽에서 잠깐 빠졌다가 다시 나오는 경우를 거른다.
    private static final int MISSES_TO_RELEASE = 2;

    private static final String INSERT = """
            INSERT INTO current_warning (region_id, region_name, type, preliminary, level, announced_at,
                effective_from, effective_to, release_text, release_from, release_until, missed_count)
            VALUES (:regionId, :regionName, :type, :preliminary, :level, :announcedAt,
                :effectiveFrom, :effectiveTo, :releaseText, :releaseFrom, :releaseUntil, 0)
            """;

    private static final String UPDATE = """
            UPDATE current_warning
            SET region_name = :regionName, level = :level, announced_at = :announcedAt,
                effective_from = :effectiveFrom, effective_to = :effectiveTo, release_text = :releaseText,
                release_from = :releaseFrom, release_until = :releaseUntil, missed_count = 0
            WHERE id = :id
            """;

    // 같은 발표의 같은 변화가 이미 있으면 아무것도 바꾸지 않는다.
    private static final String INSERT_HISTORY = """
            INSERT INTO warning_history (region_id, region_name, type, preliminary, change_type, level,
                announced_at, effective_from, release_text, detected_at)
            VALUES (:regionId, :regionName, :type, :preliminary, :changeType, :level,
                :announcedAt, :effectiveFrom, :releaseText, :detectedAt)
            ON DUPLICATE KEY UPDATE id = id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public WarningStore(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 현황 전체를 한 트랜잭션으로 반영하고, 변화 종류마다 몇 건이었는지 돌려준다. */
    @Transactional
    public Map<WarningChangeType, Integer> replaceWith(List<Warning> snapshot, LocalDateTime collectedAt) {
        Map<WarningChangeType, Integer> changes = new EnumMap<>(WarningChangeType.class);
        if (!lockCollection(collectedAt)) {
            return changes;
        }

        Map<Warning.Key, Warning> incoming = new LinkedHashMap<>();
        // 기상청이 같은 줄을 두 번 보내는 경우가 있다.
        snapshot.forEach(warning -> incoming.put(warning.key(), warning));

        Map<Warning.Key, Stored> stored = new HashMap<>();
        jdbcTemplate.query("SELECT * FROM current_warning", this::toStored)
                .forEach(row -> stored.put(row.warning().key(), row));

        incoming.forEach((key, warning) -> {
            Stored before = stored.get(key);
            if (before == null) {
                jdbcTemplate.update(INSERT, parameters(warning));
                record(changes, warning, WarningChangeType.ISSUED, collectedAt);
            } else if (!before.warning().equals(warning)) {
                jdbcTemplate.update(UPDATE, parameters(warning).addValue("id", before.id()));
                record(changes, warning, WarningChangeType.CHANGED, collectedAt);
            } else if (before.missedCount() > 0) {
                setMissedCount(before.id(), 0);
            }
        });

        stored.forEach((key, before) -> {
            if (incoming.containsKey(key)) {
                return;
            }
            boolean replaced = key.preliminary()
                    && incoming.containsKey(new Warning.Key(key.regionId(), key.type(), false));
            int missedCount = before.missedCount() + 1;
            if (replaced || missedCount >= MISSES_TO_RELEASE) {
                jdbcTemplate.update("DELETE FROM current_warning WHERE id = :id", Map.of("id", before.id()));
                record(changes, before.warning(),
                        replaced ? WarningChangeType.REPLACED : WarningChangeType.RELEASED, collectedAt);
            } else {
                setMissedCount(before.id(), missedCount);
            }
        });

        jdbcTemplate.update(
                "UPDATE warning_collection SET last_success_at = :collectedAt WHERE id = :id",
                Map.of("collectedAt", Timestamp.valueOf(collectedAt), "id", WarningCollectionEntity.ID));
        return changes;
    }

    /** 코스에 연결해 둔 구역 번호 전체. */
    public List<String> findLinkedRegionIds() {
        return jdbcTemplate.queryForList(
                "SELECT DISTINCT region_id FROM course_warning_region ORDER BY region_id", Map.of(), String.class);
    }

    /** 한 줄을 잠가 동시에 도는 수집을 줄 세우고, 이미 반영한 것보다 먼저 받은 현황이면 false를 돌려준다. */
    private boolean lockCollection(LocalDateTime collectedAt) {
        Map<String, Object> id = Map.of("id", WarningCollectionEntity.ID);
        jdbcTemplate.update("INSERT IGNORE INTO warning_collection (id) VALUES (:id)", id);
        LocalDateTime last = jdbcTemplate.queryForObject(
                "SELECT last_success_at FROM warning_collection WHERE id = :id FOR UPDATE",
                id, (resultSet, rowNumber) -> dateTime(resultSet, "last_success_at"));
        return last == null || collectedAt.isAfter(last);
    }

    private void setMissedCount(long id, int missedCount) {
        jdbcTemplate.update(
                "UPDATE current_warning SET missed_count = :missedCount WHERE id = :id",
                Map.of("id", id, "missedCount", missedCount));
    }

    private void record(
            Map<WarningChangeType, Integer> changes,
            Warning warning,
            WarningChangeType changeType,
            LocalDateTime detectedAt
    ) {
        jdbcTemplate.update(INSERT_HISTORY, parameters(warning)
                .addValue("changeType", changeType.name())
                .addValue("detectedAt", Timestamp.valueOf(detectedAt)));
        changes.merge(changeType, 1, Integer::sum);
    }

    private MapSqlParameterSource parameters(Warning warning) {
        return new MapSqlParameterSource()
                .addValue("regionId", warning.regionId())
                .addValue("regionName", warning.regionName())
                .addValue("type", warning.type())
                .addValue("preliminary", warning.preliminary())
                .addValue("level", warning.level().name())
                .addValue("announcedAt", timestamp(warning.announcedAt()))
                .addValue("effectiveFrom", timestamp(warning.effectiveFrom()))
                .addValue("effectiveTo", timestamp(warning.effectiveTo()))
                .addValue("releaseText", warning.releaseText())
                .addValue("releaseFrom", timestamp(warning.releaseFrom()))
                .addValue("releaseUntil", timestamp(warning.releaseUntil()));
    }

    private Stored toStored(ResultSet resultSet, int rowNumber) throws SQLException {
        return new Stored(
                resultSet.getLong("id"),
                resultSet.getInt("missed_count"),
                new Warning(
                        resultSet.getString("region_id"),
                        resultSet.getString("region_name"),
                        resultSet.getString("type"),
                        WarningLevel.valueOf(resultSet.getString("level")),
                        dateTime(resultSet, "announced_at"),
                        dateTime(resultSet, "effective_from"),
                        dateTime(resultSet, "effective_to"),
                        resultSet.getString("release_text"),
                        dateTime(resultSet, "release_from"),
                        dateTime(resultSet, "release_until")
                )
        );
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static LocalDateTime dateTime(ResultSet resultSet, String column) throws SQLException {
        Timestamp value = resultSet.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }

    private record Stored(long id, int missedCount, Warning warning) {
    }
}
