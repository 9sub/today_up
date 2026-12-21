package org.example.todayup.worker.warning;

import java.time.LocalDateTime;
import org.example.todayup.warning.domain.WarningLevel;

/** 특보현황 한 줄을 저장할 모양으로 바꾼 것. */
public record Warning(
        String regionId,
        String regionName,
        String type,
        WarningLevel level,
        LocalDateTime announcedAt,
        LocalDateTime effectiveFrom,
        LocalDateTime effectiveTo,
        String releaseText,
        LocalDateTime releaseFrom,
        LocalDateTime releaseUntil
) {

    public boolean preliminary() {
        return level == WarningLevel.PRELIMINARY;
    }

    public Key key() {
        return new Key(regionId, type, preliminary());
    }

    /** 같은 특보인지 가르는 기준. 수준은 넣지 않아 주의보가 경보로 오르면 "바뀜"이 된다. */
    public record Key(String regionId, String type, boolean preliminary) {
    }
}
