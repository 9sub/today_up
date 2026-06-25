package org.example.todayup.forecast.presentation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.presentation.response.CourseCardSummaryResponse;
import org.example.todayup.forecast.presentation.response.CourseOptionResponse;
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.example.todayup.forecast.presentation.response.ForecastResponse;
import org.example.todayup.forecast.presentation.response.MountainCardResponse;
import org.example.todayup.forecast.presentation.response.SearchDateOptionResponse;
import org.example.todayup.forecast.service.ForecastService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ForecastController {

    private final ForecastService forecastService;

    @GetMapping("/forecasts")
    public ResponseEntity<List<ForecastResponse>> getForecasts(
            @RequestParam Integer gridId,
            @RequestParam(defaultValue = "SHORT") ForecastType type
    ) {
        return ResponseEntity.ok(forecastService.getForecasts(gridId, type));
    }

    @GetMapping("/card/mountain/{mountainId}/forecast")
    public ResponseEntity<List<ForecastResponse>> getMountainForecast(@PathVariable Long mountainId) {
        return ResponseEntity.ok(forecastService.getMountainForecast(mountainId));
    }

    @GetMapping("/card/mountain")
    public ResponseEntity<List<MountainCardResponse>> getMountainCards() {
        return ResponseEntity.ok(forecastService.getMountainCards());
    }

    @GetMapping("/card/mountain/{mountainId}/course")
    public ResponseEntity<List<CourseOptionResponse>> getCourseOptions(@PathVariable Long mountainId) {
        return ResponseEntity.ok(forecastService.getCourseOptions(mountainId));
    }

    @GetMapping("/card/search/dates")
    public ResponseEntity<List<SearchDateOptionResponse>> getSearchDateOptions(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate baseDate
    ) {
        return ResponseEntity.ok(forecastService.getSearchDateOptions(baseDate));
    }

    @GetMapping("/card/mountain/course/{courseId}")
    public ResponseEntity<CourseCardSummaryResponse> getCourseCardSummary(
            @PathVariable Long courseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date
    ) {
        return ResponseEntity.ok(forecastService.getCourseCardSummary(courseId, date));
    }

    @GetMapping("/card/course/{courseId}/forecast")
    public ResponseEntity<CourseForecastResponse> getCourseForecast(
            @PathVariable Long courseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startDateTime,
            @RequestParam(defaultValue = "false") boolean altitudeCorrection
    ) {
        return ResponseEntity.ok(forecastService.getCourseForecast(courseId, startDateTime, altitudeCorrection));
    }

    @GetMapping("/card/course/{courseId}/packing-recommendation")
    public ResponseEntity<PackingRecommendationResponse> getPackingRecommendation(
            @PathVariable Long courseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startDateTime,
            @RequestParam(defaultValue = "false") boolean altitudeCorrection
    ) {
        return ResponseEntity.ok(forecastService.getPackingRecommendation(courseId, startDateTime, altitudeCorrection));
    }

    @GetMapping("/card/course/{courseId}/packing-recommendation/stream")
    public SseEmitter streamPackingRecommendation(
            @PathVariable Long courseId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startDateTime,
            @RequestParam(defaultValue = "false") boolean altitudeCorrection
    ) {
        return forecastService.streamPackingRecommendation(courseId, startDateTime, altitudeCorrection);
    }
}
