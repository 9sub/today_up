package org.example.todayup.ai.presentation.response;

import java.util.List;

public record PackingRecommendationResponse(
        String summary,
        List<String> essentials,
        List<String> optionalItems,
        List<String> cautionItems,
        String source
) {
}
