package org.example.todayup.dev;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dev/forecasts")
@RequiredArgsConstructor
public class DevForecastSeedController {

    private final DevForecastSeedService devForecastSeedService;

    @PostMapping("/seed")
    public ResponseEntity<DevForecastSeedResponse> seed(
            @RequestParam(defaultValue = "122") Long courseId
    ) {
        return ResponseEntity.ok(devForecastSeedService.seed(courseId));
    }

    @PostMapping("/seed-all")
    public ResponseEntity<DevForecastSeedResponse> seedAll() {
        return ResponseEntity.ok(devForecastSeedService.seedAll());
    }
}
