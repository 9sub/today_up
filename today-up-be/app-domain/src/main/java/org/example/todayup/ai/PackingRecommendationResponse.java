package org.example.todayup.ai;

import java.time.Duration;
import java.util.List;

public record PackingRecommendationResponse(
        String summary,
        List<String> essentials,
        List<String> optionalItems,
        List<String> cautionItems,
        String source
) {

    /** "만드는 중" 표시를 두는 시간. AI 호출 한 번(재시도 포함)보다 길어야 만드는 도중에 사라지지 않는다. */
    public static final Duration PENDING_TTL = Duration.ofMinutes(2);

    public static PackingRecommendationResponse pending() {
        return new PackingRecommendationResponse(
                "AI 준비물 추천을 생성 중입니다.",
                List.of(),
                List.of(),
                List.of(),
                "PENDING"
        );
    }
}
