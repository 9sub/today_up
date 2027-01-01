package org.example.todayup.mountain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.image.entity.ImageEntity;
import org.example.todayup.mountain.domain.Level;

@Table(name = "course")
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class CourseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "total_distance")
    private double totalDistance;

    private int altitude;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Level level;

    @Column(name = "total_duration")
    private double totalDuration;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mountain_id")
    private MountainEntity mountainEntity;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id")
    private ImageEntity imageEntity;

    // 코스에서 가장 높은 지점. 경로가 정상 500m 안을 지나면 정상 좌표다.
    // tools/build_course_highest_points.py가 미리 계산해 initdb에 넣는다.
    private Double highestLatitude;

    private Double highestLongitude;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "highest_grid_id")
    private GridEntity highestGridEntity;

    private Boolean passesSummit;

    // 출발부터 최고점까지 경로 거리(km).
    private Double distanceToHighestKm;

    // 경로가 최고점 뒤에 산 아래로 내려가면 true(순환·종주 코스). 그 남은 경로가 하산 길이다.
    // false면 경로 전체가 오르는 길이고 같은 길로 내려온다.
    private Boolean descendsAlongRoute;

    // 최고점 뒤 하산 길에서 다시 오르는 높이(m). 능선을 오르내리는 만큼 하산이 길어진다.
    @Column(name = "descent_climb_m")
    private Integer descentClimbMeters;

    // 경로가 가장 길게 지나는 중기예보 지역. tools/build_course_midterm_regions.py가 미리 계산해 initdb에 넣는다.
    @Column(length = 20)
    private String midtermRegionId;
}
