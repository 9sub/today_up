package org.example.todayup.warning.presentation;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.example.todayup.warning.presentation.response.CourseWarningsResponse;
import org.example.todayup.warning.presentation.response.CurrentWarningsResponse;
import org.example.todayup.warning.service.WarningService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class WarningController {

    private final WarningService warningService;

    /** 지금 내려진 육상 특보 전체를 산에 걸리는 것과 그 밖의 지역으로 나눠 돌려준다. */
    @GetMapping("/warnings")
    public ResponseEntity<CurrentWarningsResponse> getCurrentWarnings() {
        return ResponseEntity.ok(warningService.getCurrentWarnings());
    }

    /** 이 코스를 그 시각에 출발할 때 알아야 할 특보. */
    @GetMapping("/courses/{courseId}/warnings")
    public ResponseEntity<CourseWarningsResponse> getCourseWarnings(
            @PathVariable Long courseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDateTime
    ) {
        return ResponseEntity.ok(warningService.getCourseWarnings(courseId, startDateTime));
    }
}
