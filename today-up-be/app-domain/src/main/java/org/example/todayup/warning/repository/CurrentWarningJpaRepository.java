package org.example.todayup.warning.repository;

import java.util.List;
import org.example.todayup.warning.entity.CurrentWarningEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CurrentWarningJpaRepository extends JpaRepository<CurrentWarningEntity, Long> {

    @Query("""
            select w from CurrentWarningEntity w
            where w.regionId in (
                select r.regionId from CourseWarningRegionEntity r where r.courseId = :courseId
            )
            """)
    List<CurrentWarningEntity> findAllByCourseId(@Param("courseId") Long courseId);
}
