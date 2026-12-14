package org.example.todayup.forecast.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.example.todayup.forecast.presentation.response.MountainCardResponse;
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

        assertThat(card.weatherMetric().surfaceTemperature()).isEqualTo(3.0);
    }

    @Test
    void mountainCardFallsBackToLatestForecastWhenNoFutureForecastExists() {
        GridEntity grid = saveMountainWithCourse();
        LocalDateTime thisHour = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        saveForecast(grid, thisHour.minusDays(2), 1.0);
        saveForecast(grid, thisHour.minusHours(1), 2.0);

        MountainCardResponse card = findTestMountainCard();

        assertThat(card.weatherMetric().surfaceTemperature()).isEqualTo(2.0);
    }

    private MountainCardResponse findTestMountainCard() {
        return forecastService.getMountainCards().stream()
                .filter(card -> MOUNTAIN_NAME.equals(card.mountainName()))
                .findFirst()
                .orElseThrow();
    }

    private GridEntity saveMountainWithCourse() {
        GridEntity grid = gridJpaRepository.save(GridEntity.of(60, 127));
        MountainEntity mountain = mountainJpaRepository.save(MountainEntity.builder()
                .code(9999)
                .name(MOUNTAIN_NAME)
                .altitude(1000)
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
                .build());
        return grid;
    }

    private void saveForecast(GridEntity grid, LocalDateTime dateTime, double temperature) {
        forecastJpaRepository.save(ForecastEntity.builder()
                .gridEntity(grid)
                .type(ForecastType.SHORT)
                .dateTime(dateTime)
                .temperature(temperature)
                .precipitation("0.0mm")
                .precipitationProbability(10.0)
                .precipitationType(PrecipitationType.NONE)
                .sky(Sky.SUNNY)
                .humidity(50.0)
                .windDir(WindDirection.SW)
                .windSpeed(1.0)
                .snowAccumulation("0.0cm")
                .build());
    }
}
