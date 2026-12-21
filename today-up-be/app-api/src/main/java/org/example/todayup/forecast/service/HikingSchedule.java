package org.example.todayup.forecast.service;

import java.time.LocalDateTime;

/** 출발, 최고점 도착, 하산 시각. */
public record HikingSchedule(LocalDateTime startAt, LocalDateTime arrivalAt, LocalDateTime descentAt) {
}
