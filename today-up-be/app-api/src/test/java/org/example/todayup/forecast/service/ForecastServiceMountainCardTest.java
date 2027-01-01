package org.example.todayup.forecast.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.forecast.entity.DailyTemperatureEntity;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.example.todayup.forecast.entity.MidtermForecastEntity;
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.example.todayup.forecast.presentation.response.MidtermForecastResponse;
import org.example.todayup.forecast.presentation.response.MountainCardResponse;
import org.example.todayup.forecast.repository.DailyTemperatureJpaRepository;
import org.example.todayup.forecast.repository.ForecastJpaRepository;
import org.example.todayup.forecast.repository.MidtermForecastJpaRepository;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.grid.repository.GridJpaRepository;
import org.example.todayup.image.entity.ImageEntity;
import org.example.todayup.image.repository.ImageJpaRepository;
import org.example.todayup.mountain.domain.Level;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.CoursePointJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForecastServiceMountainCardTest {

    private static final String MOUNTAIN_NAME = "테스트산";

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ForecastService forecastService;

    @Autowired
    private ForecastJpaRepository forecastJpaRepository;

    @Autowired
    private DailyTemperatureJpaRepository dailyTemperatureJpaRepository;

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

    @Autowired
    private MidtermForecastJpaRepository midtermForecastJpaRepository;

    @Test
    void mountainCardUsesNearestForecastAtOrAfterNow() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime thisHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        saveForecast(grid, thisHour.minusDays(2), 1.0);
        saveForecast(grid, thisHour.minusHours(1), 2.0);
        saveForecast(grid, thisHour.plusHours(1), 3.0);
        saveForecast(grid, thisHour.plusHours(5), 4.0);

        MountainCardResponse card = findTestMountainCard();

        assertThat(card.weatherMetric().temperature()).isEqualTo(3.0);
    }

    @Test
    void mountainCardFallsBackToLatestForecastWhenNoFutureForecastExists() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime thisHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        saveForecast(grid, thisHour.minusDays(2), 1.0);
        saveForecast(grid, thisHour.minusHours(1), 2.0);

        MountainCardResponse card = findTestMountainCard();

        assertThat(card.weatherMetric().temperature()).isEqualTo(2.0);
    }

    @Test
    void mountainCardsUseTheSameNumberOfQueriesNoMatterHowManyMountains() {
        saveMountainsWithForecast(1);
        long queriesForOne = countQueriesOfMountainCards(1);

        saveMountainsWithForecast(9);
        long queriesForTen = countQueriesOfMountainCards(10);

        assertThat(queriesForOne).isEqualTo(2);
        assertThat(queriesForTen).isEqualTo(2);
    }

    @Test
    void mountainCardsDoNotQueryForecastsWhenThereAreNoMountains() {
        assertThat(countQueriesOfMountainCards(0)).isEqualTo(1);
    }

    @Test
    void sameForecastCannotBeSavedTwice() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(grid, nextHour, 3.0);

        assertThatThrownBy(() -> saveForecast(grid, nextHour, 9.0))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void mountainCardShowsForecastValuesWithoutAltitudeFormula() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(grid, nextHour, 5.0);

        MountainCardResponse card = findTestMountainCard();

        assertThat(card.weatherMetric().dateTime()).isEqualTo(nextHour);
        assertThat(card.weatherMetric().temperature()).isEqualTo(5.0);
        assertThat(card.weatherMetric().windSpeed()).isEqualTo(1.0);
    }

    @Test
    void courseForecastLeavesMissingValuesEmpty() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(grid, nextHour, 5.0);
        saveForecast(grid, nextHour.plusHours(1), 5.0);
        dailyTemperatureJpaRepository.save(DailyTemperatureEntity.builder()
                .gridEntity(grid)
                .date(nextHour.toLocalDate())
                .highestTemperature(7.0)
                .build());

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), nextHour);

        assertThat(response.arrivalCard().temperature()).isEqualTo(5.0);
        assertThat(response.startCard().highestTemperature()).isEqualTo(7.0);
        assertThat(response.startCard().lowestTemperature()).isNull();
    }

    @Test
    void courseForecastCalculatesSunTimeFromMountainLocation() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime startAt = LocalDate.of(2026, 12, 15).atTime(9, 0);
        saveForecast(grid, startAt, 5.0);

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), startAt);

        assertThat(response.sunrise()).isEqualTo(LocalTime.of(7, 39));
        assertThat(response.sunset()).isEqualTo(LocalTime.of(17, 15));
        assertThat(response.startCard().sunset()).isEqualTo(LocalTime.of(17, 15));
    }

    @Test
    void courseForecastUsesActualTemperatureWhenWindIsWeak() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime startAt = LocalDate.of(2026, 12, 15).atTime(9, 0);
        saveForecast(grid, startAt, -3.0);

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), startAt);

        assertThat(response.startCard().apparentTemperature()).isEqualTo(-3.0);
    }

    @Test
    void courseForecastDoesNotBorrowForecastFromFarAwayTime() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(grid, nextHour, 5.0);

        assertThat(forecastService.getCourseForecast(findTestCourseId(), nextHour.minusHours(3)).startCard()).isNotNull();
        assertThat(forecastService.getCourseForecast(findTestCourseId(), nextHour.minusHours(6)).startCard()).isNull();
        assertThat(forecastService.getCourseForecast(findTestCourseId(), nextHour.plusHours(1)).startCard()).isNull();
    }

    @Test
    void cardsShowPrecipitationProbabilityAndType() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(grid, nextHour, 0.0, 60.0, PrecipitationType.SNOW);

        MountainCardResponse card = findTestMountainCard();
        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), nextHour);

        assertThat(card.weatherMetric().precipitationProbability()).isEqualTo(60.0);
        assertThat(card.weatherMetric().precipitationTypeDescription()).isEqualTo("눈");
        assertThat(response.startCard().precipitationProbability()).isEqualTo(60.0);
        assertThat(response.startCard().precipitationTypeDescription()).isEqualTo("눈");
    }

    @Test
    void missingPrecipitationProbabilityStaysEmptyInsteadOfZero() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(grid, nextHour, 0.0, null, PrecipitationType.NONE);

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), nextHour);

        assertThat(findTestMountainCard().weatherMetric().precipitationProbability()).isNull();
        assertThat(response.startCard().precipitationProbability()).isNull();
        assertThat(response.startCard().probabilityDescription()).isEqualTo("강수확률 정보 없음");
    }

    @Test
    void summitCardUsesCourseHighestPointGrid() {
        GridEntity highestGrid = gridJpaRepository.save(GridEntity.of(61, 128));
        GridEntity mountainGrid = saveMountainWithCourse(highestGrid);
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(mountainGrid, nextHour, 5.0);
        saveForecast(mountainGrid, nextHour.plusHours(1), 5.0);
        saveForecast(highestGrid, nextHour.plusHours(1), -2.0);

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), nextHour);

        assertThat(response.startCard().temperature()).isEqualTo(5.0);
        assertThat(response.arrivalCard().temperature()).isEqualTo(-2.0);
    }

    @Test
    void courseForecastShowsWorseMidtermForecastOfLatestIssueWhenShortForecastIsMissing() {
        saveMountainWithCourse();
        LocalDateTime startAt = LocalDate.now().plusDays(6).atTime(11, 30);
        saveMidtermForecast(startAt, "202612301800", "PM", "흐리고 눈", 90);
        saveMidtermForecast(startAt, "202612311800", "AM", "맑음", 10);
        saveMidtermForecast(startAt, "202612311800", "PM", "구름많고 비/눈", 60);

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), startAt);

        assertThat(response.startCard()).isNull();
        assertThat(response.midtermForecast())
                .isEqualTo(new MidtermForecastResponse("충북", "구름 많고 비/눈", "CLOUDY", "SLEET", 60));
    }

    @Test
    void courseForecastIgnoresMidtermForecastOutsideHikingHours() {
        saveMountainWithCourse();
        LocalDateTime startAt = LocalDate.now().plusDays(6).atTime(13, 0);
        saveMidtermForecast(startAt, "202612311800", "AM", "흐리고 눈", 90);
        saveMidtermForecast(startAt, "202612311800", "PM", "맑음", 10);

        assertThat(forecastService.getCourseForecast(findTestCourseId(), startAt).midtermForecast().weather())
                .isEqualTo("맑음");
    }

    @Test
    void courseForecastPrefersShortForecastToMidtermForecast() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime startAt = LocalDate.now().plusDays(4).atTime(9, 0);
        saveForecast(grid, startAt, 5.0);
        saveMidtermForecast(startAt, "202612311800", "AM", "흐리고 눈", 90);

        CourseForecastResponse response = forecastService.getCourseForecast(findTestCourseId(), startAt);

        assertThat(response.startCard()).isNotNull();
        assertThat(response.midtermForecast()).isNull();
    }

    @Test
    void courseThatDescendsAlongRouteGoesDownTheRestOfTheRouteFromTheHighestPoint() {
        // 출발 → 최고점 2km → 경로 끝 3km. 최고점 뒤 길에서 300m를 다시 오른다.
        GridEntity startGrid = gridJpaRepository.save(GridEntity.of(60, 127));
        GridEntity highestGrid = gridJpaRepository.save(GridEntity.of(61, 128));
        GridEntity endGrid = gridJpaRepository.save(GridEntity.of(62, 129));
        MountainEntity mountain = saveMountain(startGrid);
        CourseEntity course = courseJpaRepository.save(CourseEntity.builder()
                .name("테스트 순환 코스")
                .level(Level.EASY)
                .altitude(1000)
                .totalDistance(5.0)
                .totalDuration(4.0)
                .mountainEntity(mountain)
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/course.png")))
                .highestGridEntity(highestGrid)
                .distanceToHighestKm(2.0)
                .descendsAlongRoute(true)
                .descentClimbMeters(300)
                .build());
        saveCoursePoint(course, 37.0, startGrid);
        saveCoursePoint(course, 37.018, highestGrid);
        saveCoursePoint(course, 37.045, endGrid);

        LocalDateTime startAt = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(startGrid, startAt, 5.0);
        saveForecast(highestGrid, startAt.plusHours(1), -2.0);
        saveForecast(startGrid, startAt.plusHours(3), 1.0);
        saveForecast(endGrid, startAt.plusHours(3), 8.0);

        CourseForecastResponse response = forecastService.getCourseForecast(course.getId(), startAt);

        // 정상: 최고점까지 2km ÷ 시속 2km = 1시간.
        assertThat(response.arrivalDateTime()).isEqualTo(startAt.plusHours(1));
        assertThat(response.arrivalCard().temperature()).isEqualTo(-2.0);
        // 하산: 남은 3km ÷ 시속 3km = 1시간, 다시 오르는 300m ÷ 시간당 300m = 1시간.
        assertThat(response.descentDateTime()).isEqualTo(startAt.plusHours(3));
        // 하산 카드는 출발점이 아니라 경로 끝의 구역을 쓴다.
        assertThat(response.descentCard().temperature()).isEqualTo(8.0);
    }

    @Test
    void courseThatEndsHighComesBackTheSameWay() {
        GridEntity startGrid = gridJpaRepository.save(GridEntity.of(60, 127));
        GridEntity endGrid = gridJpaRepository.save(GridEntity.of(62, 129));
        MountainEntity mountain = saveMountain(startGrid);
        CourseEntity course = courseJpaRepository.save(CourseEntity.builder()
                .name("테스트 편도 코스")
                .level(Level.EASY)
                .altitude(1000)
                .totalDistance(6.0)
                .totalDuration(3.0)
                .mountainEntity(mountain)
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/course.png")))
                .highestGridEntity(endGrid)
                .distanceToHighestKm(6.0)
                .descendsAlongRoute(false)
                .descentClimbMeters(0)
                .build());
        saveCoursePoint(course, 37.0, startGrid);
        saveCoursePoint(course, 37.054, endGrid);

        LocalDateTime startAt = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        saveForecast(startGrid, startAt, 5.0);
        saveForecast(endGrid, startAt.plusHours(3), -2.0);
        saveForecast(startGrid, startAt.plusHours(5), 4.0);
        saveForecast(endGrid, startAt.plusHours(5), -3.0);

        CourseForecastResponse response = forecastService.getCourseForecast(course.getId(), startAt);

        // 경로 전체 6km를 시속 2km로 오르고, 같은 길 6km를 시속 3km로 내려온다.
        assertThat(response.arrivalDateTime()).isEqualTo(startAt.plusHours(3));
        assertThat(response.descentDateTime()).isEqualTo(startAt.plusHours(5));
        // 하산 카드는 출발점의 구역을 쓴다.
        assertThat(response.descentCard().temperature()).isEqualTo(4.0);
    }

    private MountainEntity saveMountain(GridEntity grid) {
        return mountainJpaRepository.save(MountainEntity.builder()
                .code(9998)
                .name("테스트 순환산")
                .altitude(1000)
                .latitude(37.5665)
                .longitude(126.978)
                .description("테스트용 산")
                .gridEntity(grid)
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/mountain.png")))
                .build());
    }

    private void saveCoursePoint(CourseEntity course, double latitude, GridEntity grid) {
        coursePointJpaRepository.save(CoursePointEntity.builder()
                .courseEntity(course)
                .latitude(latitude)
                .longitude(127.0)
                .gridEntity(grid)
                .build());
    }

    private Long findTestCourseId() {
        return forecastService.getCourseOptions(findTestMountainCard().mountainId()).getFirst().courseId();
    }

    private void saveMountainsWithForecast(int count) {
        LocalDateTime nextHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        for (int i = 0; i < count; i++) {
            saveForecast(saveMountainWithCourse(), nextHour, 5.0);
        }
    }

    private long countQueriesOfMountainCards(int expectedCards) {
        // 저장하면서 메모리에 남은 엔티티를 비워야 실제 요청처럼 DB에서 읽는다.
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        assertThat(forecastService.getMountainCards())
                .filteredOn(card -> MOUNTAIN_NAME.equals(card.mountainName()))
                .hasSize(expectedCards)
                .allSatisfy(card -> assertThat(card.weatherMetric()).isNotNull());

        return statistics.getPrepareStatementCount();
    }

    private MountainCardResponse findTestMountainCard() {
        return forecastService.getMountainCards().stream()
                .filter(card -> MOUNTAIN_NAME.equals(card.mountainName()))
                .findFirst()
                .orElseThrow();
    }

    private GridEntity saveMountainWithCourse() {
        return saveMountainWithCourse(null);
    }

    private GridEntity saveMountainWithCourse(GridEntity highestGrid) {
        GridEntity grid = gridJpaRepository.save(GridEntity.of(60, 127));
        MountainEntity mountain = mountainJpaRepository.save(MountainEntity.builder()
                .code(9999)
                .name(MOUNTAIN_NAME)
                .altitude(1000)
                .latitude(37.5665)
                .longitude(126.978)
                .description("테스트용 산")
                .gridEntity(grid)
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/mountain.png")))
                .build());
        courseJpaRepository.save(CourseEntity.builder()
                .name("테스트 코스")
                .level(Level.EASY)
                .altitude(1000)
                .totalDistance(1.0)
                .totalDuration(1.0)
                .mountainEntity(mountain)
                .imageEntity(imageJpaRepository.save(ImageEntity.create("https://example.com/course.png")))
                .highestGridEntity(highestGrid)
                .midtermRegionId("11C10000")
                .build());
        return grid;
    }

    private void saveMidtermForecast(LocalDateTime startAt, String issuedAt, String period, String text, int probability) {
        midtermForecastJpaRepository.save(MidtermForecastEntity.builder()
                .landRegionId("11C10000")
                .temperatureRegionId("11C10301")
                .regionName("충북")
                .issuedAt(issuedAt)
                .forecastDate(startAt.toLocalDate())
                .period(period)
                .forecastText(text)
                .precipitationProbability(probability)
                .build());
    }

    private void saveForecast(GridEntity grid, LocalDateTime dateTime, double temperature) {
        saveForecast(grid, dateTime, temperature, 10.0, PrecipitationType.NONE);
    }

    private void saveForecast(
            GridEntity grid,
            LocalDateTime dateTime,
            double temperature,
            Double precipitationProbability,
            PrecipitationType precipitationType
    ) {
        forecastJpaRepository.save(ForecastEntity.builder()
                .gridEntity(grid)
                .type(ForecastType.SHORT)
                .dateTime(dateTime)
                .temperature(temperature)
                .precipitation("강수없음")
                .precipitationProbability(precipitationProbability)
                .precipitationType(precipitationType)
                .sky(Sky.SUNNY)
                .humidity(50.0)
                .windDir(WindDirection.SW)
                .windSpeed(1.0)
                .snowAccumulation("적설없음")
                .build());
    }
}
