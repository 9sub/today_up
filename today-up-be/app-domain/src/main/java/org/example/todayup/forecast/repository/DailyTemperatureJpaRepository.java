package org.example.todayup.forecast.repository;

import org.example.todayup.forecast.entity.DailyTemperatureEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyTemperatureJpaRepository extends JpaRepository<DailyTemperatureEntity, Long> {
}
