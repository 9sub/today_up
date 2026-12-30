package org.example.todayup.hiking.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.example.todayup.hiking.entity.HikingPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HikingPlanJpaRepository extends JpaRepository<HikingPlanEntity, Long> {

    @Query("select p from HikingPlanEntity p join fetch p.host where p.linkToken = :linkToken")
    Optional<HikingPlanEntity> findWithHost(@Param("linkToken") String linkToken);

    @Query("select p from HikingPlanEntity p join fetch p.host where p.host.id = :hostId order by p.id desc")
    List<HikingPlanEntity> findAllByHost(@Param("hostId") Long hostId);

    /** 투표할 때 쓴다(FOR SHARE). 투표끼리는 기다리지 않고, 확정이 끝날 때까지는 기다린다. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select p from HikingPlanEntity p where p.linkToken = :linkToken")
    Optional<HikingPlanEntity> findForVote(@Param("linkToken") String linkToken);

    /** 확정, 후보 추가, 참여할 때 쓴다(FOR UPDATE). 같은 산행의 다른 변경이 끝날 때까지 기다린다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from HikingPlanEntity p where p.linkToken = :linkToken")
    Optional<HikingPlanEntity> findForUpdate(@Param("linkToken") String linkToken);
}
