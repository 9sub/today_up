package org.example.todayup.hiking.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** "이 후보에 갈 수 있어요". 후보와 사람이 기본 키라서 한 사람이 같은 후보를 두 번 고를 수 없다. */
@Entity
@Table(name = "hiking_vote")
@IdClass(HikingVoteEntity.Key.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class HikingVoteEntity {

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private HikingCandidateEntity candidate;

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participant_id", nullable = false)
    private HikingParticipantEntity participant;

    public record Key(Long candidate, Long participant) implements Serializable {
    }
}
