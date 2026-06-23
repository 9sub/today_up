package org.example.todayup.forecast.repository;

import java.time.LocalDate;
import java.util.Optional;
import org.example.todayup.forecast.entity.DailyTemperatureEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyTemperatureJpaRepository extends JpaRepository<DailyTemperatureEntity, Long> {

    Optional<DailyTemperatureEntity> findFirstByGridEntityIdAndDate(Integer gridId, LocalDate date);

    void deleteAllByDateBetween(LocalDate startDate, LocalDate endDate);
}
