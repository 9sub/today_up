package org.example.todayup.mountain.repository;

import org.example.todayup.mountain.entity.MountainEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MountainJpaRepository extends JpaRepository<MountainEntity, Long> {
}
