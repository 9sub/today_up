package org.example.todayup.warning.repository;

import org.example.todayup.warning.entity.WarningCollectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarningCollectionJpaRepository extends JpaRepository<WarningCollectionEntity, Integer> {
}
