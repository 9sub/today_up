package org.example.todayup.mountain.repository;

import java.time.LocalDate;
import java.util.Optional;
import org.example.todayup.mountain.entity.SunTimeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SunTimeJpaRepository extends JpaRepository<SunTimeEntity, Long> {

    Optional<SunTimeEntity> findFirstByMountainEntityIdAndDate(Long mountainId, LocalDate date);

    void deleteAllByDateBetween(LocalDate startDate, LocalDate endDate);
}
