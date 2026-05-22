package org.example.todayup.mountain.repository;

import org.example.todayup.mountain.entity.SunTimeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SunTimeJpaRepository extends JpaRepository<SunTimeEntity, Long> {
}
