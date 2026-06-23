package org.example.todayup.forecast.presentation.response;

import java.time.LocalDate;

public record SearchDateOptionResponse(
        LocalDate date,
        String label
) {
}
