package org.example.todayup.hiking.repository;

import java.util.Collection;
import java.util.List;
import org.example.todayup.hiking.entity.HikingVoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HikingVoteJpaRepository extends JpaRepository<HikingVoteEntity, HikingVoteEntity.Key> {

    /** 이미 고른 후보면 아무 일도 하지 않는다. 버튼을 연달아 눌러도 오류가 나지 않게 한다. */
    @Modifying
    @Query(value = "INSERT IGNORE INTO hiking_vote (candidate_id, participant_id) VALUES (:candidateId, :participantId)",
            nativeQuery = true)
    void insertIfAbsent(@Param("candidateId") Long candidateId, @Param("participantId") Long participantId);

    @Modifying
    @Query("delete from HikingVoteEntity v where v.candidate.id = :candidateId and v.participant.id = :participantId")
    void deleteVote(@Param("candidateId") Long candidateId, @Param("participantId") Long participantId);

    @Query("select v from HikingVoteEntity v where v.candidate.plan.id in :planIds")
    List<HikingVoteEntity> findAllByPlanIds(@Param("planIds") Collection<Long> planIds);
}
