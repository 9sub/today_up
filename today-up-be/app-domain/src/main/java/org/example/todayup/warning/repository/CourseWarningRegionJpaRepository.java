package org.example.todayup.warning.repository;

import java.util.List;
import org.example.todayup.warning.entity.CourseWarningRegionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CourseWarningRegionJpaRepository
        extends JpaRepository<CourseWarningRegionEntity, CourseWarningRegionEntity.Key> {

    /** 산마다 코스들이 걸리는 구역을 모은 것. */
    @Query("""
            select distinct m.id as mountainId, m.name as mountainName,
                   m.latitude as latitude, m.longitude as longitude, r.regionId as regionId
            from CourseWarningRegionEntity r
            join CourseEntity c on c.id = r.courseId
            join c.mountainEntity m
            order by m.name
            """)
    List<MountainRegion> findMountainRegions();

    interface MountainRegion {
        Long getMountainId();

        String getMountainName();

        Double getLatitude();

        Double getLongitude();

        String getRegionId();
    }
}
