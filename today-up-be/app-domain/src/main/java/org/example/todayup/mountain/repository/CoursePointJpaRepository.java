package org.example.todayup.mountain.repository;

import java.util.List;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoursePointJpaRepository extends JpaRepository<CoursePointEntity, Long> {

    List<CoursePointEntity> findAllByCourseEntityIdOrderByIdAsc(Long courseId);
}
