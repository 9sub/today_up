package org.example.todayup.forecast.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ForecastJpaRepository extends JpaRepository<ForecastEntity, Long> {

    List<ForecastEntity> findAllByGridEntityIdAndTypeOrderByDateTimeAsc(Integer gridId, ForecastType type);

    List<ForecastEntity> findAllByGridEntityIdInAndTypeOrderByDateTimeAsc(Collection<Integer> gridIds, ForecastType type);

    List<ForecastEntity> findTop24ByGridEntityIdAndTypeOrderByDateTimeAsc(Integer gridId, ForecastType type);

    void deleteAllByTypeAndDateTimeBetween(ForecastType type, LocalDateTime startDateTime, LocalDateTime endDateTime);
}
