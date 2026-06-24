package org.example.todayup.ai;

import java.util.List;

public record PackingRecommendationResponse(
        String summary,
        List<String> essentials,
        List<String> optionalItems,
        List<String> cautionItems,
        String source
) {
}
