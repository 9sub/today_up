package org.example.todayup.dev;

import java.time.LocalDateTime;

public record DevSafetyAlertResponse(
        long id,
        String area,
        String type,
        String level,
        String message,
        LocalDateTime announcedAt
) {
}
