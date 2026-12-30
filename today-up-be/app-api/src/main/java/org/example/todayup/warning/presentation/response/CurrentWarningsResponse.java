package org.example.todayup.warning.presentation.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param checkedAt 특보를 마지막으로 제대로 확인한 시각. 한 번도 없으면 null
 * @param available 확인한 지 오래되지 않아 믿을 수 있는지. false면 빈 목록이 "특보 없음"을 뜻하지 않고, 목록도 비운다
 */
public record CurrentWarningsResponse(
        LocalDateTime checkedAt,
        boolean available,
        List<MountainWarningsResponse> mountains,
        List<WarningResponse> otherRegions
) {

    /** 위도·경도는 정상의 위치다. 화면이 지도에 산을 표시할 때 쓴다. */
    public record MountainWarningsResponse(
            Long mountainId,
            String mountainName,
            Double latitude,
            Double longitude,
            List<WarningResponse> warnings
    ) {
    }
}
