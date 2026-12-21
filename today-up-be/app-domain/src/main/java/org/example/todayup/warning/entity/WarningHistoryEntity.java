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
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.todayup.warning.domain.WarningChangeType;
import org.example.todayup.warning.domain.WarningLevel;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 특보가 새로 나오거나 바뀌거나 해제된 기록. 같은 발표의 같은 변화는 한 번만 남는다. */
@Entity
@Table(name = "warning_history", uniqueConstraints = @UniqueConstraint(
        name = "uk_warning_history",
        columnNames = {"region_id", "type", "preliminary", "announced_at", "change_type"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class WarningHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "region_id", nullable = false, length = 8)
    private String regionId;

    @Column(name = "region_name", nullable = false, length = 50)
    private String regionName;

    @Column(nullable = false, length = 20)
    private String type;

    @Column(nullable = false)
    private boolean preliminary;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "change_type", nullable = false, length = 20)
    private WarningChangeType changeType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private WarningLevel level;

    @Column(name = "announced_at", nullable = false)
    private LocalDateTime announcedAt;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "release_text", length = 100)
    private String releaseText;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;
}
