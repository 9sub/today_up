package org.example.todayup.warning.presentation.response;

import java.time.LocalDateTime;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.warning.entity.CurrentWarningEntity;

/**
 * @param title         강풍주의보, 대설 예비특보처럼 화면에 그대로 쓰는 이름
 * @param type          강풍, 대설처럼 수준을 뺀 종류. 기상청이 보낸 그대로라 정해진 목록이 없다
 * @param regionId      기상청 특보구역 번호. 화면이 지도에서 구역을 찾을 때 쓴다
 * @param inEffect      지금 발효 중인지
 * @param effectiveTo   예비특보만 있다. 발효가 예상되는 시간대의 끝
 * @param releaseFrom   해제 예고 시간대의 시작. 예고가 없으면 null
 * @param releaseUntil  해제 예고 시간대의 끝. 예고가 없으면 null
 */
public record WarningResponse(
        String title,
        String type,
        WarningLevel level,
        String regionId,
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
                warning.getType(),
                warning.getLevel(),
                warning.getRegionId(),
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
