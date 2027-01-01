package org.example.todayup.forecast.repository;

import java.time.LocalDate;
import java.util.List;
import org.example.todayup.forecast.entity.MidtermForecastEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MidtermForecastJpaRepository extends JpaRepository<MidtermForecastEntity, Long> {

    List<MidtermForecastEntity> findAllByLandRegionIdAndForecastDateOrderByIssuedAtDesc(
            String landRegionId,
            LocalDate forecastDate
    );
}
