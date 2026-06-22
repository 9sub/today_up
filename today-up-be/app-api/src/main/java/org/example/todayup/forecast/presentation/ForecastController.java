package org.example.todayup.forecast.presentation;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.example.todayup.forecast.presentation.response.ForecastResponse;
import org.example.todayup.forecast.service.ForecastService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ForecastController {

    private final ForecastService forecastService;

    @GetMapping("/forecasts")
    public ResponseEntity<List<ForecastResponse>> getForecasts(
            @RequestParam Integer gridId,
            @RequestParam(defaultValue = "ULTRA_SHORT") ForecastType type
    ) {
        return ResponseEntity.ok(forecastService.getForecasts(gridId, type));
    }

    @GetMapping("/card/mountain/{mountainId}/forecast")
    public ResponseEntity<List<ForecastResponse>> getMountainForecast(@PathVariable Long mountainId) {
        return ResponseEntity.ok(forecastService.getMountainForecast(mountainId));
    }

    @GetMapping("/card/course/{courseId}/forecast")
    public ResponseEntity<CourseForecastResponse> getCourseForecast(@PathVariable Long courseId) {
        return ResponseEntity.ok(forecastService.getCourseForecast(courseId));
    }
}
