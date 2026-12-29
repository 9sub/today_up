package org.example.todayup.hiking.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.example.todayup.hiking.entity.HikingCandidateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HikingCandidateJpaRepository extends JpaRepository<HikingCandidateEntity, Long> {

    List<HikingCandidateEntity> findAllByPlanId(Long planId);

    Optional<HikingCandidateEntity> findByIdAndPlanId(Long id, Long planId);

    @Query("""
            select c from HikingCandidateEntity c
            join fetch c.course course
            join fetch course.mountainEntity mountain
            left join fetch mountain.imageEntity
            where c.plan.id in :planIds
            order by c.startAt, c.id
            """)
    List<HikingCandidateEntity> findAllWithCourse(@Param("planIds") Collection<Long> planIds);
}
