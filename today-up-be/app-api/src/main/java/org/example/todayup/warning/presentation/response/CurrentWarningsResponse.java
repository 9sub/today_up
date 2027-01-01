package org.example.todayup.warning.presentation.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param checkedAt 특보를 마지막으로 제대로 확인한 시각. 한 번도 없으면 null
 * @param available 확인한 지 오래되지 않아 믿을 수 있는지. false면 빈 목록이 "특보 없음"을 뜻하지 않고, 목록도 비운다
 * @param mountains         특보가 내려진 산만 담는다
 * @param mountainLocations 지도에 표시할 산 전체. 특보가 없는 산도 들어 있다
 */
public record CurrentWarningsResponse(
        LocalDateTime checkedAt,
        boolean available,
        List<MountainWarningsResponse> mountains,
        List<WarningResponse> otherRegions,
        List<MountainLocationResponse> mountainLocations
) {

    public record MountainWarningsResponse(Long mountainId, String mountainName, List<WarningResponse> warnings) {
    }

    /** 위도·경도는 정상의 위치다. */
    public record MountainLocationResponse(Long mountainId, String mountainName, double latitude, double longitude) {
    }
}
