package org.example.todayup.mountain.repository;

import org.example.todayup.mountain.entity.CoursePointEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoursePointJpaRepository extends JpaRepository<CoursePointEntity, Long> {
}
