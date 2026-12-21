package org.example.todayup.warning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 코스가 걸리는 기상특보 구역. tools/build_course_warning_regions.py가 미리 계산해 initdb에 넣는다.
 * 초기 데이터를 넣을 때 코스를 지웠다가 다시 만들기 때문에 외래 키를 걸지 않고, 코스와 함께 다시 채운다.
 */
@Entity
@Table(name = "course_warning_region", indexes = @Index(name = "idx_course_warning_region", columnList = "region_id"))
@IdClass(CourseWarningRegionEntity.Key.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Getter
public class CourseWarningRegionEntity {

    @Id
    @Column(name = "course_id")
    private Long courseId;

    @Id
    @Column(name = "region_id", length = 8)
    private String regionId;

    public record Key(Long courseId, String regionId) implements Serializable {
    }
}
