package org.example.todayup.dev;

public record DevSafetyAlertRequest(
        String area,
        String type,
        String level,
        String message
) {
}
