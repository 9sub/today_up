package org.example.todayup.hiking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.todayup.user.entity.UserEntity;

/** 친구들과 날짜와 코스를 정하는 산행 하나. 링크를 받은 사람만 볼 수 있다. */
@Entity
@Table(name = "hiking_plan")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class HikingPlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 링크 주소에 넣는 무작위 값. 대소문자가 다르면 다른 링크이므로 bin 정렬을 쓴다.
    @Column(name = "link_token", nullable = false, unique = true,
            columnDefinition = "varchar(22) character set utf8mb4 collate utf8mb4_bin")
    private String linkToken;

    @Column(nullable = false, length = 30)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_id", nullable = false)
    private UserEntity host;

    // 비어 있으면 아직 고르는 중이다. 상태를 따로 저장하지 않아 둘이 어긋날 일이 없다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_candidate_id")
    private HikingCandidateEntity confirmedCandidate;

    public boolean isConfirmed() {
        return confirmedCandidate != null;
    }

    public void confirm(HikingCandidateEntity candidate) {
        this.confirmedCandidate = candidate;
    }

    public void cancelConfirmation() {
        this.confirmedCandidate = null;
    }
}
