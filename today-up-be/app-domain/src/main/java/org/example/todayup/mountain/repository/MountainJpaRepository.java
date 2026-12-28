package org.example.todayup.mountain.repository;

import java.util.List;
import org.example.todayup.mountain.entity.MountainEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MountainJpaRepository extends JpaRepository<MountainEntity, Long> {

    List<MountainEntity> findAllByOrderByNameAsc();

    /** 사진이 있고, 사진이 있는 코스도 있는 산을 사진과 함께 가져온다. */
    @Query("""
            select m
            from MountainEntity m
            join fetch m.imageEntity
            where exists (
                select 1
                from CourseEntity c
                where c.mountainEntity = m
                  and c.imageEntity is not null
            )
            order by m.name
            """)
    List<MountainEntity> findAllForCards();
}
