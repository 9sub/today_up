package org.example.todayup.forecast.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.example.todayup.ai.service.PackingRecommendationService;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.grid.repository.GridJpaRepository;
import org.example.todayup.mountain.domain.Level;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@AutoConfigureMockMvc
@SpringBootTest
class PackingRecommendationStreamConnectionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private GridJpaRepository gridJpaRepository;

    @Autowired
    private MountainJpaRepository mountainJpaRepository;

    @Autowired
    private CourseJpaRepository courseJpaRepository;

    @MockitoBean
    private PackingRecommendationService packingRecommendationService;

    private GridEntity grid;
    private MountainEntity mountain;
    private CourseEntity course;

    @BeforeEach
    void saveCourse() {
        grid = gridJpaRepository.save(GridEntity.of(60, 127));
        mountain = mountainJpaRepository.save(MountainEntity.builder()
                .code(9996)
                .name("테스트산")
                .altitude(1000)
                .latitude(37.5665)
                .longitude(126.978)
                .description("테스트용 산")
                .gridEntity(grid)
                .build());
        course = courseJpaRepository.save(CourseEntity.builder()
                .name("테스트 코스")
                .level(Level.EASY)
                .totalDistance(3.0)
                .totalDuration(2.0)
                .altitude(1000)
                .mountainEntity(mountain)
                .build());
    }

    @AfterEach
    void deleteCourse() {
        // 다른 테스트가 같은 DB를 쓰므로 넣은 것을 지운다.
        courseJpaRepository.delete(course);
        mountainJpaRepository.delete(mountain);
        gridJpaRepository.delete(grid);
    }

    @Test
    void returnsTheDbConnectionWhileWaitingForAi() throws Exception {
        // 끝나지 않는 emitter를 돌려줘 AI를 계속 기다리는 상황을 만든다.
        when(packingRecommendationService.stream(any())).thenReturn(new SseEmitter());

        mockMvc.perform(get("/api/card/course/{courseId}/packing-recommendation/stream", course.getId())
                        .param("startDateTime", "2026-12-29T09:00:00"))
                .andExpect(request().asyncStarted());

        verify(packingRecommendationService).stream(any());
        assertThat(dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections()).isZero();
    }
}
