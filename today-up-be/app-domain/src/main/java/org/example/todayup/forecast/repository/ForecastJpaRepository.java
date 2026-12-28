package org.example.todayup.forecast.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ForecastJpaRepository extends JpaRepository<ForecastEntity, Long> {

    List<ForecastEntity> findAllByGridEntityIdAndTypeOrderByDateTimeAsc(Integer gridId, ForecastType type);

    List<ForecastEntity> findAllByGridEntityIdInAndTypeOrderByDateTimeAsc(Collection<Integer> gridIds, ForecastType type);

    /** 구역마다 now 이후 가장 가까운 예보. */
    @Query("""
            select f
            from ForecastEntity f
            join (
                select n.gridEntity.id as gridId, min(n.dateTime) as dateTime
                from ForecastEntity n
                where n.gridEntity.id in :gridIds
                  and n.type = :type
                  and n.dateTime >= :now
                group by n.gridEntity.id
            ) nearest on f.gridEntity.id = nearest.gridId and f.dateTime = nearest.dateTime
            where f.type = :type
            """)
    List<ForecastEntity> findNearestByGridIds(
            @Param("gridIds") Collection<Integer> gridIds,
            @Param("type") ForecastType type,
            @Param("now") LocalDateTime now
    );

    /** 구역마다 가장 늦은 시각의 예보. */
    @Query("""
            select f
            from ForecastEntity f
            join (
                select n.gridEntity.id as gridId, max(n.dateTime) as dateTime
                from ForecastEntity n
                where n.gridEntity.id in :gridIds
                  and n.type = :type
                group by n.gridEntity.id
            ) latest on f.gridEntity.id = latest.gridId and f.dateTime = latest.dateTime
            where f.type = :type
            """)
    List<ForecastEntity> findLatestByGridIds(
            @Param("gridIds") Collection<Integer> gridIds,
            @Param("type") ForecastType type
    );
}
