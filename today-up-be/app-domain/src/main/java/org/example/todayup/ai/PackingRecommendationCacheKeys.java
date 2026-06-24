package org.example.todayup.ai;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class PackingRecommendationCacheKeys {

    private static final DateTimeFormatter CACHE_DATE_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;

    private PackingRecommendationCacheKeys() {
    }

    public static String create(PackingRecommendationRequest request) {
        LocalDateTime normalizedStartDateTime = request.startDateTime() == null
                ? LocalDateTime.now()
                : request.startDateTime();
        return "ai-packing:%s:%s:%s:%s".formatted(
                request.courseId(),
                normalizedStartDateTime.format(CACHE_DATE_FORMATTER),
                toTimeBucket(normalizedStartDateTime),
                request.altitudeCorrectionApplied()
        );
    }

    private static String toTimeBucket(LocalDateTime dateTime) {
        int hour = dateTime.getHour();
        if (hour < 6) {
            return "night";
        }
        if (hour < 12) {
            return "morning";
        }
        if (hour < 18) {
            return "afternoon";
        }
        return "evening";
    }
}
