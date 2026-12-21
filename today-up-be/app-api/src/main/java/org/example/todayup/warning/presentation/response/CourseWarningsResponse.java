package org.example.todayup.warning.presentation.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param checkedAt            특보를 마지막으로 제대로 확인한 시각. 한 번도 없으면 null
 * @param available            확인한 지 오래되지 않아 믿을 수 있는지. false면 두 목록을 비운다
 * @param duringHike           산행 시간과 겹치는 특보
 * @param releasedBeforeStart  지금 발효 중이지만 출발 전에 해제가 예고된 특보
 */
public record CourseWarningsResponse(
        LocalDateTime checkedAt,
        boolean available,
        List<WarningResponse> duringHike,
        List<WarningResponse> releasedBeforeStart
) {
}
