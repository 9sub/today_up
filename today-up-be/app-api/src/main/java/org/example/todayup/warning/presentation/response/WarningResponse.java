package org.example.todayup.warning.presentation.response;

import java.time.LocalDateTime;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.warning.entity.CurrentWarningEntity;

/**
 * @param title         강풍주의보, 대설 예비특보처럼 화면에 그대로 쓰는 이름
 * @param inEffect      지금 발효 중인지
 * @param effectiveTo   예비특보만 있다. 발효가 예상되는 시간대의 끝
 * @param releaseFrom   해제 예고 시간대의 시작. 예고가 없으면 null
 * @param releaseUntil  해제 예고 시간대의 끝. 예고가 없으면 null
 */
public record WarningResponse(
        String title,
        WarningLevel level,
        String regionName,
        boolean inEffect,
        LocalDateTime announcedAt,
        LocalDateTime effectiveFrom,
        LocalDateTime effectiveTo,
        LocalDateTime releaseFrom,
        LocalDateTime releaseUntil
) {

    public static WarningResponse of(CurrentWarningEntity warning, LocalDateTime now) {
        return new WarningResponse(
                warning.getLevel().titleOf(warning.getType()),
                warning.getLevel(),
                warning.getRegionName(),
                !warning.isPreliminary() && !warning.getEffectiveFrom().isAfter(now),
                warning.getAnnouncedAt(),
                warning.getEffectiveFrom(),
                warning.getEffectiveTo(),
                warning.getReleaseFrom(),
                warning.getReleaseUntil()
        );
    }
}
