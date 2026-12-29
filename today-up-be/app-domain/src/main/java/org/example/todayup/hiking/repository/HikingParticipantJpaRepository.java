package org.example.todayup.hiking.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.example.todayup.hiking.entity.HikingParticipantEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HikingParticipantJpaRepository extends JpaRepository<HikingParticipantEntity, Long> {

    int countByPlanId(Long planId);

    boolean existsByPlanIdAndName(Long planId, String name);

    Optional<HikingParticipantEntity> findByPlanIdAndTokenHash(Long planId, String tokenHash);

    List<HikingParticipantEntity> findAllByPlanIdInOrderByJoinOrder(Collection<Long> planIds);
}
