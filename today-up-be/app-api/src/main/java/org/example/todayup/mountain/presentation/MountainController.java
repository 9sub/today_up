package org.example.todayup.mountain.presentation;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.mountain.presentation.response.CourseDetailResponse;
import org.example.todayup.mountain.presentation.response.MountainDetailResponse;
import org.example.todayup.mountain.presentation.response.MountainSummaryResponse;
import org.example.todayup.mountain.service.MountainService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MountainController {

    private final MountainService mountainService;

    @GetMapping("/mountains")
    public ResponseEntity<List<MountainSummaryResponse>> getMountains() {
        return ResponseEntity.ok(mountainService.getMountains());
    }

    @GetMapping("/mountains/{mountainId}")
    public ResponseEntity<MountainDetailResponse> getMountain(@PathVariable Long mountainId) {
        return ResponseEntity.ok(mountainService.getMountain(mountainId));
    }

    @GetMapping("/courses/{courseId}")
    public ResponseEntity<CourseDetailResponse> getCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(mountainService.getCourse(courseId));
    }
}
