package org.example.todayup.mock;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping({"/api/mock", "/mock"})
public class MockApiController {

    private static final String IMAGE_URL = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee";

    @GetMapping("/health")
    public Map<String, Object> health() {
        return map(
                "status", "ok",
                "service", "today-up-mock-api"
        );
    }

    @PostMapping({"/user/sign-in", "/auth/sign-in"})
    public Map<String, Object> signIn() {
        return map(
                "value", "mock-access-token",
                "accessToken", "mock-access-token"
        );
    }

    @PostMapping({"/user/sign-up", "/auth/sign-up"})
    public ResponseEntity<Void> signUp() {
        return ResponseEntity.ok().build();
    }

    @GetMapping("/user")
    public Map<String, Object> user() {
        return mockUser("한사랑산악인");
    }

    @GetMapping("/user/nickname")
    public ResponseEntity<Void> checkNickname() {
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/user/nickname")
    public Map<String, Object> updateNickname(@RequestParam(defaultValue = "한사랑산악인") String nickname) {
        return mockUser(nickname);
    }

    @PatchMapping("/user/image")
    public Map<String, Object> updateProfileImage() {
        return mockUser("한사랑산악인");
    }

    @GetMapping("/card/mountain")
    public List<Map<String, Object>> mountains() {
        return List.of(
                mountain(1, "북한산", "서울 근교 대표 산행지", "SUNNY", "NONE", 23.5, 18.2),
                mountain(2, "관악산", "능선 조망이 좋은 코스", "CLOUDY", "NONE", 21.0, 16.7),
                mountain(3, "치악산", "긴 능선과 숲길이 이어지는 산", "OVERCAST", "RAIN", 19.2, 14.5)
        );
    }

    @GetMapping("/card/mountain/{mountainId}/course")
    public List<Map<String, Object>> courses(@PathVariable int mountainId) {
        return List.of(
                map("courseId", mountainId * 100 + 1, "courseName", "정상 왕복 코스"),
                map("courseId", mountainId * 100 + 2, "courseName", "능선 순환 코스"),
                map("courseId", mountainId * 100 + 3, "courseName", "초보 추천 코스")
        );
    }

    @GetMapping("/card/mountain/{mountainId}/forecast")
    public List<Map<String, Object>> mountainForecast(@PathVariable int mountainId) {
        LocalDateTime base = LocalDateTime.now().withMinute(0).withSecond(0).withNano(0);
        List<Map<String, Object>> forecasts = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            forecasts.add(map(
                    "dateTime", base.plusHours(i).toString(),
                    "temperature", 22 + (i % 5),
                    "precipitationType", i % 6 == 0 ? "RAIN" : "NONE",
                    "sky", i % 4 == 0 ? "CLOUDY" : "SUNNY"
            ));
        }
        return forecasts;
    }

    @GetMapping("/card/course/{courseId}/forecast")
    public Map<String, Object> courseForecast(@PathVariable int courseId) {
        return map(
                "startCard", weatherCard("출발", LocalDateTime.now().plusHours(1), "매우 좋음", 22.0),
                "arrivalCard", weatherCard("도착", LocalDateTime.now().plusHours(4), "좋음", 19.5),
                "adjustedArrivalCard", weatherCard("보정 도착", LocalDateTime.now().plusHours(4), "좋음", 18.8),
                "descentCard", weatherCard("하산", LocalDateTime.now().plusHours(6), "약간 나쁨", 21.0),
                "courseAltitude", 836,
                "recommendComment", "오전 산행에 적합한 날씨입니다.",
                "adjustedRecommendComment", "정상 부근은 체감온도가 낮아 바람막이를 준비하세요.",
                "aiPackingRecommendation", map(
                        "summary", "오전 산행 기본 장비와 정상 바람 대비 장비를 챙기세요.",
                        "essentials", List.of("등산화", "충분한 물", "간식", "방풍 자켓"),
                        "optionalItems", List.of("여분 양말", "얇은 겉옷"),
                        "cautionItems", List.of("정상 부근 체감온도 저하에 주의하세요."),
                        "source", "MOCK"
                )
        );
    }

    @GetMapping("/card/mountain/course/{courseId}")
    public Map<String, Object> forecastFrontCard(@PathVariable int courseId) {
        return map(
                "mountainId", 1,
                "mountainName", "북한산",
                "mountainImageUrl", IMAGE_URL,
                "courseId", courseId,
                "courseName", "정상 왕복 코스",
                "courseImageUrl", IMAGE_URL,
                "distance", 6.8,
                "duration", 3.5,
                "sunrise", "05:18:00",
                "sunset", "19:47:00"
        );
    }

    @GetMapping("/card/mountain/course/{courseId}/schedule")
    public Map<String, Object> forecastBackCard(@PathVariable int courseId) {
        return map(
                "date", LocalDate.now().toString(),
                "startTime", "08:00:00",
                "descentTime", "13:30:00",
                "mountainName", "북한산",
                "courseName", "정상 왕복 코스",
                "distance", 6.8,
                "startForecast", simpleForecast(22.0),
                "arrivalForecast", simpleForecast(19.5),
                "descentForecast", simpleForecast(23.0),
                "highestTemperature", 27.0,
                "lowestTemperature", 17.0,
                "hikingActivityStatus", "좋음"
        );
    }

    @GetMapping("/card/interaction/keyword")
    public Map<String, Object> keywords() {
        return map(
                "weatherKeywords", List.of(keyword(1, "맑음"), keyword(2, "흐림"), keyword(3, "바람")),
                "rainKeywords", List.of(keyword(11, "비"), keyword(12, "소나기"), keyword(13, "눈")),
                "etceteraKeywords", List.of(keyword(21, "미끄러움"), keyword(22, "혼잡"), keyword(23, "쾌적"))
        );
    }

    @GetMapping({
            "/card/interaction/report/{courseId}",
            "/card/interaction/report/me",
            "/card/interaction/report/me/like"
    })
    public List<Map<String, Object>> reports(@RequestParam(defaultValue = "10") int pageSize) {
        int size = Math.max(1, Math.min(6, pageSize - 1));
        List<Map<String, Object>> reports = new ArrayList<>();
        for (int i = 1; i <= size; i++) {
            reports.add(report(i));
        }
        return reports;
    }

    @PostMapping("/card/interaction/report")
    public Map<String, Object> createReport() {
        return report(99);
    }

    @PostMapping("/card/interaction/report/like/{reportId}")
    public Map<String, Object> toggleLike(@PathVariable long reportId) {
        return map("reportId", reportId, "liked", true, "likeCount", 13);
    }

    private static Map<String, Object> mockUser(String nickname) {
        return map(
                "nickname", nickname,
                "loginId", "mock-user",
                "imageUrl", IMAGE_URL
        );
    }

    private static Map<String, Object> mountain(
            int id,
            String name,
            String description,
            String sky,
            String precipitationType,
            double surfaceTemperature,
            double topTemperature
    ) {
        return map(
                "mountainId", id,
                "mountainName", name,
                "mountainImageUrl", IMAGE_URL,
                "mountainDescription", description,
                "weatherMetric", map(
                        "precipitationType", precipitationType,
                        "sky", sky,
                        "surfaceTemperature", surfaceTemperature,
                        "topTemperature", topTemperature
                )
        );
    }

    private static Map<String, Object> weatherCard(
            String title,
            LocalDateTime dateTime,
            String hikingActivity,
            double temperature
    ) {
        return map(
                "title", title,
                "dateTime", dateTime.toString(),
                "hikingActivity", hikingActivity,
                "temperature", temperature,
                "apparentTemperature", temperature - 1.2,
                "temperatureDescription", "산행하기 무난한 기온입니다.",
                "precipitation", "0.0",
                "probabilityDescription", "강수 가능성 낮음",
                "precipitationType", "NONE",
                "sky", "SUNNY",
                "skyDescription", "맑음",
                "windSpeed", 1.8,
                "windSpeedDescription", "약한 바람",
                "humidity", 55,
                "humidityDescription", "쾌적한 습도",
                "highestTemperature", 27.0,
                "lowestTemperature", 17.0
        );
    }

    private static Map<String, Object> simpleForecast(double temperature) {
        return map(
                "temperature", temperature,
                "windSpeed", 2.1,
                "apparentTemperature", temperature - 0.8,
                "precipitationProbability", 10.0,
                "sky", "맑음",
                "humidity", 58.0
        );
    }

    private static Map<String, Object> keyword(int id, String name) {
        return map("id", id, "name", name);
    }

    private static Map<String, Object> report(int id) {
        return map(
                "reportId", id,
                "reportType", id % 2 == 0 ? "SAFE" : "WEATHER",
                "createdAt", LocalDateTime.of(LocalDate.now(), LocalTime.of(9 + id, 0)).toString(),
                "nickname", "mock-user-" + id,
                "userImageUrl", IMAGE_URL,
                "imageUrl", IMAGE_URL,
                "content", "Mock 산행 리포트입니다. 코스 상태와 날씨를 확인했습니다.",
                "likeCount", 10 + id,
                "isLiked", id % 2 == 0,
                "weatherKeywords", List.of("맑음", "바람"),
                "rainKeywords", List.of("강수없음"),
                "etceteraKeywords", List.of("쾌적")
        );
    }

    private static Map<String, Object> map(Object... entries) {
        if (entries.length % 2 != 0) {
            throw new IllegalArgumentException("entries must be key-value pairs");
        }

        java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
        for (int i = 0; i < entries.length; i += 2) {
            result.put((String) entries[i], entries[i + 1]);
        }
        return result;
    }
}
