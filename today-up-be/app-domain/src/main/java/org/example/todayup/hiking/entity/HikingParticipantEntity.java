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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 링크로 들어와 이름을 적은 사람. 로그인하지 않으므로 계정과 이어져 있지 않다. */
@Entity
@Table(name = "hiking_participant", uniqueConstraints = {
        @UniqueConstraint(name = "uk_hiking_participant_order", columnNames = {"plan_id", "join_order"}),
        @UniqueConstraint(name = "uk_hiking_participant_name", columnNames = {"plan_id", "name"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class HikingParticipantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private HikingPlanEntity plan;

    @Column(nullable = false, length = 10)
    private String name;

    // 들어온 순서(1부터). 화면에서 이름 색을 정하는 데 쓴다.
    @Column(name = "join_order", nullable = false)
    private int joinOrder;

    // 본인 확인 값의 SHA-256. 원래 값은 본인 브라우저에만 있다.
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;
}
