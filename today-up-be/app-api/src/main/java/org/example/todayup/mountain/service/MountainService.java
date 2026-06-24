package org.example.todayup.mountain.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.image.entity.ImageEntity;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.exception.MountainExceptionCode;
import org.example.todayup.mountain.presentation.response.CourseDetailResponse;
import org.example.todayup.mountain.presentation.response.CoursePointResponse;
import org.example.todayup.mountain.presentation.response.CourseSummaryResponse;
import org.example.todayup.mountain.presentation.response.MountainDetailResponse;
import org.example.todayup.mountain.presentation.response.MountainSummaryResponse;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.CoursePointJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MountainService {

    private final MountainJpaRepository mountainJpaRepository;
    private final CourseJpaRepository courseJpaRepository;
    private final CoursePointJpaRepository coursePointJpaRepository;

    @Transactional(readOnly = true)
    public List<MountainSummaryResponse> getMountains() {
        return mountainJpaRepository.findAllByOrderByNameAsc().stream()
                .map(this::toMountainSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public MountainDetailResponse getMountain(Long mountainId) {
        MountainEntity mountain = mountainJpaRepository.findById(mountainId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.MOUNTAIN_NOT_FOUND));
        List<CourseSummaryResponse> courses = courseJpaRepository.findAllByMountainEntityIdOrderByNameAsc(mountainId)
                .stream()
                .map(this::toCourseSummary)
                .toList();
        GridEntity grid = mountain.getGridEntity();

        return new MountainDetailResponse(
                mountain.getId(),
                mountain.getCode(),
                mountain.getName(),
                mountain.getAltitude(),
                mountain.getDescription(),
                getImageUrl(mountain.getImageEntity()),
                getGridId(grid),
                getGridX(grid),
                getGridY(grid),
                courses
        );
    }

    @Transactional(readOnly = true)
    public CourseDetailResponse getCourse(Long courseId) {
        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        MountainEntity mountain = course.getMountainEntity();
        List<CoursePointResponse> points = coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(courseId)
                .stream()
                .map(this::toCoursePoint)
                .toList();

        return new CourseDetailResponse(
                course.getId(),
                mountain.getId(),
                mountain.getName(),
                getImageUrl(mountain.getImageEntity()),
                course.getName(),
                course.getLevel(),
                course.getTotalDistance(),
                course.getTotalDuration(),
                course.getAltitude(),
                getImageUrl(course.getImageEntity()),
                points
        );
    }

    private MountainSummaryResponse toMountainSummary(MountainEntity mountain) {
        return new MountainSummaryResponse(
                mountain.getId(),
                mountain.getCode(),
                mountain.getName(),
                mountain.getAltitude(),
                mountain.getDescription(),
                getImageUrl(mountain.getImageEntity())
        );
    }

    private CourseSummaryResponse toCourseSummary(CourseEntity course) {
        return new CourseSummaryResponse(
                course.getId(),
                course.getName(),
                course.getLevel(),
                course.getTotalDistance(),
                course.getTotalDuration(),
                course.getAltitude(),
                getImageUrl(course.getImageEntity())
        );
    }

    private CoursePointResponse toCoursePoint(CoursePointEntity point) {
        GridEntity grid = point.getGridEntity();
        return new CoursePointResponse(
                point.getId(),
                point.getLatitude(),
                point.getLongitude(),
                getGridId(grid),
                getGridX(grid),
                getGridY(grid)
        );
    }

    private String getImageUrl(ImageEntity image) {
        if (image == null) {
            return null;
        }
        return image.getImageUrl();
    }

    private Integer getGridId(GridEntity grid) {
        if (grid == null) {
            return null;
        }
        return grid.getId();
    }

    private Integer getGridX(GridEntity grid) {
        if (grid == null) {
            return null;
        }
        return grid.getX();
    }

    private Integer getGridY(GridEntity grid) {
        if (grid == null) {
            return null;
        }
        return grid.getY();
    }
}
