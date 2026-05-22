package org.example.todayup.grid.repository;

import org.example.todayup.grid.entity.GridEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GridJpaRepository extends JpaRepository<GridEntity, Integer> {
}
