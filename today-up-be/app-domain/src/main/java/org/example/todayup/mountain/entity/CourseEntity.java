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
}
