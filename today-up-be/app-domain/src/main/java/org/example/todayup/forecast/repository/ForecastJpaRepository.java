package org.example.todayup.forecast.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ForecastJpaRepository extends JpaRepository<ForecastEntity, Long> {

    List<ForecastEntity> findAllByGridEntityIdAndTypeOrderByDateTimeAsc(Integer gridId, ForecastType type);

    List<ForecastEntity> findAllByGridEntityIdInAndTypeOrderByDateTimeAsc(Collection<Integer> gridIds, ForecastType type);

    Optional<ForecastEntity> findFirstByGridEntityIdAndTypeAndDateTimeGreaterThanEqualOrderByDateTimeAsc(
            Integer gridId,
            ForecastType type,
            LocalDateTime dateTime
    );

    Optional<ForecastEntity> findFirstByGridEntityIdAndTypeOrderByDateTimeDesc(Integer gridId, ForecastType type);

    void deleteAllByTypeAndDateTimeBetween(ForecastType type, LocalDateTime startDateTime, LocalDateTime endDateTime);
}
