package org.example.todayup.mountain.service;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.grid.repository.GridJpaRepository;
import org.example.todayup.image.entity.ImageEntity;
import org.example.todayup.image.repository.ImageJpaRepository;
import org.example.todayup.mountain.domain.Level;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.presentation.response.CourseDetailResponse;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.CoursePointJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class MountainServiceTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MountainService mountainService;

    @Autowired
    private GridJpaRepository gridJpaRepository;

    @Autowired
    private ImageJpaRepository imageJpaRepository;

    @Autowired
    private MountainJpaRepository mountainJpaRepository;

    @Autowired
    private CourseJpaRepository courseJpaRepository;

    @Autowired
    private CoursePointJpaRepository coursePointJpaRepository;

    @Test
    void courseDetailUsesTheSameNumberOfQueriesNoMatterHowManyGridsTheCourseCrosses() {
        Long shortCourseId = saveCourseCrossingGrids(1);
        Long longCourseId = saveCourseCrossingGrids(5);

        // 코스, 산, 산 사진, 코스 사진을 한 번씩 조회한다.
        assertThat(countQueriesOfCourseDetail(shortCourseId)).isEqualTo(4);
        assertThat(countQueriesOfCourseDetail(longCourseId)).isEqualTo(4);
    }

    private long countQueriesOfCourseDetail(Long courseId) {
        // 저장하면서 메모리에 남은 엔티티를 비워야 실제 요청처럼 DB에서 읽는다.
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        CourseDetailResponse course = mountainService.getCourse(courseId);

        assertThat(course.name()).isEqualTo("테스트 코스");
        assertThat(course.mountainName()).isEqualTo("테스트산");
        assertThat(course.imageUrl()).isEqualTo("https://example.com/course.svg");
        assertThat(course.mountainImageUrl()).isEqualTo("https://example.com/mountain.png");
        return statistics.getPrepareStatementCount();
    }

    private Long saveCourseCrossingGrids(int gridCount) {
        MountainEntity mountain = mountainJpaRepository.save(MountainEntity.builder()
                .code(9997)
                .name("테스트산")
                .altitude(1000)
                .latitude(37.5665)
                .longitude(126.978)
                .description("테스트용 산")
                .gridEntity(gridJpaRepository.save(GridEntity.of(60, 127)))
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/mountain.png")))
                .build());
        CourseEntity course = courseJpaRepository.save(CourseEntity.builder()
                .name("테스트 코스")
                .level(Level.EASY)
                .totalDistance(3.0)
                .totalDuration(2.0)
                .altitude(1000)
                .mountainEntity(mountain)
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/course.svg")))
                .build());
        for (int i = 0; i < gridCount; i++) {
            coursePointJpaRepository.save(CoursePointEntity.builder()
                    .courseEntity(course)
                    .latitude(37.5 + i)
                    .longitude(127.0)
                    .gridEntity(gridJpaRepository.save(GridEntity.of(60, 128 + i)))
                    .build());
        }
        return course.getId();
    }
}
