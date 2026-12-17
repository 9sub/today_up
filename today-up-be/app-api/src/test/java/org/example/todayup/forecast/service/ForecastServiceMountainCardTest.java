package org.example.todayup.forecast.service;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.example.todayup.forecast.presentation.response.MountainCardResponse;
import org.example.todayup.forecast.repository.DailyTemperatureJpaRepository;
import org.example.todayup.forecast.repository.ForecastJpaRepository;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.grid.repository.GridJpaRepository;
import org.example.todayup.image.entity.ImageEntity;
import org.example.todayup.image.repository.ImageJpaRepository;
import org.example.todayup.mountain.domain.Level;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForecastServiceMountainCardTest {

    private static final String MOUNTAIN_NAME = "테스트산";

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

    private Long findTestCourseId() {
        return forecastService.getCourseOptions(findTestMountainCard().mountainId()).getFirst().courseId();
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
                .build());
        return grid;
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
