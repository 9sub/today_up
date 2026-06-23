package org.example.todayup.ai.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.todayup.ai.client.OpenAiPackingRecommendationClient;
import org.example.todayup.ai.presentation.response.PackingRecommendationResponse;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PackingRecommendationService {

    private final OpenAiPackingRecommendationClient openAiPackingRecommendationClient;

    public PackingRecommendationResponse recommend(PackingRecommendationRequest request) {
        PackingRecommendationResponse fallback = createFallbackRecommendation(request);
        try {
            return openAiPackingRecommendationClient.generate(request)
                    .filter(this::hasRecommendation)
                    .orElse(fallback);
        } catch (RuntimeException exception) {
            log.warn("Failed to generate AI packing recommendation. courseName={}, reason={}",
                    request.courseName(), exception.getMessage());
            return fallback;
        }
    }

    private boolean hasRecommendation(PackingRecommendationResponse response) {
        return response != null
                && response.essentials() != null
                && !response.essentials().isEmpty();
    }

    private PackingRecommendationResponse createFallbackRecommendation(PackingRecommendationRequest request) {
        List<PackingForecastSnapshot> snapshots = StreamSupport.nonNullList(
                request.start(),
                request.arrival(),
                request.descent()
        );
        LinkedHashSet<String> essentials = new LinkedHashSet<>(List.of(
                "등산화",
                "충분한 물",
                "간식",
                "휴대폰 보조배터리"
        ));
        LinkedHashSet<String> optionalItems = new LinkedHashSet<>();
        LinkedHashSet<String> cautionItems = new LinkedHashSet<>();

        boolean hasRain = snapshots.stream().anyMatch(this::hasRain);
        boolean hasStrongWind = snapshots.stream().anyMatch(snapshot -> snapshot.windSpeed() >= 8.0);
        boolean hasWind = snapshots.stream().anyMatch(snapshot -> snapshot.windSpeed() >= 4.0);
        boolean hasCold = snapshots.stream().anyMatch(snapshot -> snapshot.temperature() <= 5.0 || snapshot.apparentTemperature() <= 3.0);
        boolean hasHeat = snapshots.stream().anyMatch(snapshot -> snapshot.temperature() >= 28.0);
        boolean hasHighHumidity = snapshots.stream().anyMatch(snapshot -> snapshot.humidity() >= 85.0);

        if (hasRain) {
            essentials.add("방수 자켓");
            essentials.add("배낭 방수 커버");
            cautionItems.add("강수 예보가 있어 미끄럼 대비가 필요합니다.");
        }
        if (hasWind) {
            essentials.add("방풍 자켓");
        }
        if (hasStrongWind) {
            cautionItems.add("정상이나 능선 구간에서 강한 바람에 주의하세요.");
        }
        if (hasCold) {
            essentials.add("보온 재킷");
            optionalItems.add("장갑");
            cautionItems.add("체감온도가 낮을 수 있어 보온 장비를 준비하세요.");
        }
        if (hasHeat) {
            essentials.add("여분의 물");
            optionalItems.add("모자");
            cautionItems.add("기온이 높아 탈수와 온열 질환에 주의하세요.");
        }
        if (hasHighHumidity) {
            optionalItems.add("여분 양말");
            cautionItems.add("습도가 높아 땀 배출과 노면 미끄러움에 유의하세요.");
        }
        if (request.courseAltitude() >= 1000) {
            optionalItems.add("얇은 겉옷");
        }

        return new PackingRecommendationResponse(
                "현재 예보를 기준으로 산행 기본 장비와 날씨 대응 장비를 추천했어요.",
                new ArrayList<>(essentials),
                new ArrayList<>(optionalItems),
                new ArrayList<>(cautionItems),
                "RULE_BASED"
        );
    }

    private boolean hasRain(PackingForecastSnapshot snapshot) {
        return snapshot.precipitationType() != null
                && !"NONE".equals(snapshot.precipitationType());
    }

    private static final class StreamSupport {

        private StreamSupport() {
        }

        private static List<PackingForecastSnapshot> nonNullList(PackingForecastSnapshot... snapshots) {
            List<PackingForecastSnapshot> result = new ArrayList<>();
            for (PackingForecastSnapshot snapshot : snapshots) {
                if (snapshot != null) {
                    result.add(snapshot);
                }
            }
            return result;
        }
    }
}
