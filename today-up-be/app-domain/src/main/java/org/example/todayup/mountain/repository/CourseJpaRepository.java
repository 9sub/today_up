package org.example.todayup.mountain.repository;

import java.util.List;
import org.example.todayup.mountain.entity.CourseEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseJpaRepository extends JpaRepository<CourseEntity, Long> {

    List<CourseEntity> findAllByMountainEntityIdOrderByNameAsc(Long mountainId);

    List<CourseEntity> findAllByMountainEntityIdAndImageEntityIsNotNullOrderByNameAsc(Long mountainId);

    boolean existsByMountainEntityIdAndImageEntityIsNotNull(Long mountainId);
}
