package org.example.todayup.forecast.repository;

import org.example.todayup.forecast.entity.ForecastEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ForecastJpaRepository extends JpaRepository<ForecastEntity, Long> {
}
