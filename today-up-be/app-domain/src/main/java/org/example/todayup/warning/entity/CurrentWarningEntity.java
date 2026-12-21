package org.example.todayup.warning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.todayup.warning.domain.WarningLevel;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 지금 내려져 있는 육상 특보. 워커가 5분마다 기상청 특보현황과 맞춘다. */
@Entity
@Table(name = "current_warning", uniqueConstraints = @UniqueConstraint(
        name = "uk_current_warning", columnNames = {"region_id", "type", "preliminary"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class CurrentWarningEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "region_id", nullable = false, length = 8)
    private String regionId;

    @Column(name = "region_name", nullable = false, length = 50)
    private String regionName;

    @Column(nullable = false, length = 20)
    private String type;

    // 같은 구역에 주의보가 내려진 채 경보를 예고하는 예비특보가 함께 있을 수 있어 따로 둔다.
    @Column(nullable = false)
    private boolean preliminary;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private WarningLevel level;

    @Column(name = "announced_at", nullable = false)
    private LocalDateTime announcedAt;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    // 예비특보는 발효 시각 대신 시간대(예: 18시~24시)로 온다. 그 끝 시각이고, 나머지는 비어 있다.
    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "release_text", length = 100)
    private String releaseText;

    @Column(name = "release_from")
    private LocalDateTime releaseFrom;

    // 해제 예고 시간대의 끝. 예고가 없으면 비어 있다.
    @Column(name = "release_until")
    private LocalDateTime releaseUntil;

    // 특보현황에서 연달아 빠진 횟수.
    @Column(name = "missed_count", nullable = false)
    private int missedCount;
}
