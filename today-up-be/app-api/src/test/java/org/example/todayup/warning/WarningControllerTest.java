package org.example.todayup.warning;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.example.todayup.mountain.domain.Level;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.warning.entity.CourseWarningRegionEntity;
import org.example.todayup.warning.entity.CurrentWarningEntity;
import org.example.todayup.warning.entity.WarningCollectionEntity;
import org.example.todayup.warning.repository.CourseWarningRegionJpaRepository;
import org.example.todayup.warning.repository.CurrentWarningJpaRepository;
import org.example.todayup.warning.repository.WarningCollectionJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WarningControllerTest {

    private static final String LINKED = "L1022120";
    private static final String ALSO_LINKED = "L1022920";
    private static final String NOT_LINKED = "L1072100";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MountainJpaRepository mountains;
    @Autowired
    private CourseJpaRepository courses;
    @Autowired
    private CourseWarningRegionJpaRepository links;
    @Autowired
    private CurrentWarningJpaRepository warnings;
    @Autowired
    private WarningCollectionJpaRepository collections;

    private final LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
    // 거리 6km 코스는 오르는 데 3시간, 내려오는 데 2시간으로 계산된다.
    private final LocalDateTime start = now.plusHours(10);
    private final LocalDateTime descent = start.plusHours(5);
    private Long courseId;

    @BeforeEach
    void setUp() {
        MountainEntity mountain = mountains.save(MountainEntity.builder().name("설악산").altitude(1708).description("")
                .latitude(38.119169).longitude(128.465222).build());
        courseId = saveCourse(mountain, "오색 코스");
        links.saveAll(List.of(
                new CourseWarningRegionEntity(courseId, LINKED),
                new CourseWarningRegionEntity(courseId, ALSO_LINKED),
                new CourseWarningRegionEntity(saveCourse(mountain, "한계령 코스"), LINKED)));
        collections.save(new WarningCollectionEntity(WarningCollectionEntity.ID, now.minusMinutes(4)));
    }

    @Test
    void showsOnlyWarningsThatOverlapTheHike() throws Exception {
        save(LINKED, "강풍", WarningLevel.ADVISORY, now.minusHours(3), null);
        save(LINKED, "대설", WarningLevel.PRELIMINARY, descent.minusMinutes(1), null);
        save(LINKED, "한파", WarningLevel.WARNING, now.minusHours(1), start.plusMinutes(1));
        save(LINKED, "호우", WarningLevel.PRELIMINARY, descent, null);
        save(NOT_LINKED, "건조", WarningLevel.ADVISORY, now.minusHours(1), null);

        getCourseWarnings()
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.duringHike[*].title", contains("한파경보", "강풍주의보", "대설 예비특보")))
                .andExpect(jsonPath("$.duringHike[*].type", contains("한파", "강풍", "대설")))
                .andExpect(jsonPath("$.duringHike[1].inEffect").value(true))
                .andExpect(jsonPath("$.duringHike[2].inEffect").value(false))
                .andExpect(jsonPath("$.releasedBeforeStart", hasSize(0)));
    }

    @Test
    void separatesWarningThatIsReleasedBeforeStart() throws Exception {
        save(LINKED, "강풍", WarningLevel.ADVISORY, now.minusHours(3), start);

        getCourseWarnings()
                .andExpect(jsonPath("$.duringHike", hasSize(0)))
                .andExpect(jsonPath("$.releasedBeforeStart[0].title").value("강풍주의보"));
    }

    @Test
    void groupsCurrentWarningsByMountainWithoutRepeating() throws Exception {
        save(LINKED, "강풍", WarningLevel.ADVISORY, now.minusHours(3), null);
        save(ALSO_LINKED, "강풍", WarningLevel.WARNING, now.minusHours(3), null);
        save(NOT_LINKED, "건조", WarningLevel.ADVISORY, now.minusHours(1), null);

        mockMvc.perform(get("/api/warnings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mountains", hasSize(1)))
                .andExpect(jsonPath("$.mountains[0].mountainName").value("설악산"))
                .andExpect(jsonPath("$.mountains[0].warnings[*].title", contains("강풍경보", "강풍주의보")))
                .andExpect(jsonPath("$.mountains[0].warnings[*].type", contains("강풍", "강풍")))
                .andExpect(jsonPath("$.mountains[0].warnings[*].regionId", contains(ALSO_LINKED, LINKED)))
                .andExpect(jsonPath("$.otherRegions[*].title", contains("건조주의보")))
                .andExpect(jsonPath("$.otherRegions[*].type", contains("건조")));
    }

    @Test
    void returnsLocationsOfMountainsWithoutWarningsToo() throws Exception {
        mountains.save(MountainEntity.builder().name("팔공산").altitude(1193).description("")
                .latitude(36.016389).longitude(128.695).build());
        mountains.save(MountainEntity.builder().name("위치를 모르는 산").altitude(1).description("").build());
        save(LINKED, "강풍", WarningLevel.ADVISORY, now.minusHours(3), null);

        mockMvc.perform(get("/api/warnings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mountains[*].mountainName", contains("설악산")))
                .andExpect(jsonPath("$.mountainLocations[*].mountainName", containsInAnyOrder("설악산", "팔공산")))
                .andExpect(jsonPath("$.mountainLocations[?(@.mountainName == '설악산')].latitude", contains(38.119169)))
                .andExpect(jsonPath("$.mountainLocations[?(@.mountainName == '설악산')].longitude", contains(128.465222)));
    }

    @Test
    void saysUnknownInsteadOfNoWarningWhenCollectionStopped() throws Exception {
        save(LINKED, "강풍", WarningLevel.ADVISORY, now.minusHours(3), null);
        collections.save(new WarningCollectionEntity(WarningCollectionEntity.ID, now.minusMinutes(16)));

        getCourseWarnings()
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.checkedAt").isNotEmpty())
                .andExpect(jsonPath("$.duringHike", hasSize(0)));
        mockMvc.perform(get("/api/warnings"))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.mountains", hasSize(0)));
    }

    @Test
    void returnsNotFoundForUnknownCourse() throws Exception {
        mockMvc.perform(get("/api/courses/{courseId}/warnings", 0)).andExpect(status().isNotFound());
    }

    private ResultActions getCourseWarnings() throws Exception {
        return mockMvc.perform(get("/api/courses/{courseId}/warnings", courseId).param("startDateTime", start.toString()))
                .andExpect(status().isOk());
    }

    private Long saveCourse(MountainEntity mountain, String name) {
        return courses.save(CourseEntity.builder()
                .name(name).level(Level.HARD).totalDistance(6.0).totalDuration(5.0).altitude(1708)
                .mountainEntity(mountain).build()).getId();
    }

    private void save(String regionId, String type, WarningLevel level, LocalDateTime from, LocalDateTime releaseUntil) {
        warnings.save(CurrentWarningEntity.builder()
                .regionId(regionId).regionName("속초시산지").type(type).level(level)
                .preliminary(level == WarningLevel.PRELIMINARY)
                .announcedAt(now.minusHours(4)).effectiveFrom(from).releaseUntil(releaseUntil).build());
    }
}
