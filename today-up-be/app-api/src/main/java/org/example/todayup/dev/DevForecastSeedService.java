package org.example.todayup.dev;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.forecast.entity.DailyTemperatureEntity;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.example.todayup.forecast.repository.DailyTemperatureJpaRepository;
import org.example.todayup.forecast.repository.ForecastJpaRepository;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.entity.SunTimeEntity;
import org.example.todayup.mountain.exception.MountainExceptionCode;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.CoursePointJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.example.todayup.mountain.repository.SunTimeJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DevForecastSeedService {

    private static final int SEED_DAYS = 4;
    private static final int HOURS_PER_DAY = 24;

    private final ForecastJpaRepository forecastJpaRepository;
    private final DailyTemperatureJpaRepository dailyTemperatureJpaRepository;
    private final SunTimeJpaRepository sunTimeJpaRepository;
    private final CourseJpaRepository courseJpaRepository;
    private final CoursePointJpaRepository coursePointJpaRepository;
    private final MountainJpaRepository mountainJpaRepository;

    @Transactional
    public DevForecastSeedResponse seed(Long courseId) {
        LocalDate startDate = LocalDate.now();
        LocalDate endDate = startDate.plusDays(SEED_DAYS - 1L);
        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.atTime(23, 59, 59);

        forecastJpaRepository.deleteAllByTypeAndDateTimeBetween(ForecastType.SHORT, startDateTime, endDateTime);
        dailyTemperatureJpaRepository.deleteAllByDateBetween(startDate, endDate);
        sunTimeJpaRepository.deleteAllByDateBetween(startDate, endDate);

        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        MountainEntity mountain = course.getMountainEntity();
        Map<Integer, GridEntity> grids = collectGrids(course, mountain);

        int forecastCount = 0;
        for (GridEntity grid : grids.values()) {
            for (int hourOffset = 0; hourOffset < SEED_DAYS * HOURS_PER_DAY; hourOffset++) {
                forecastJpaRepository.save(createForecast(grid, startDateTime.plusHours(hourOffset), hourOffset));
                forecastCount++;
            }
        }

        int dailyTemperatureCount = 0;
        for (GridEntity grid : grids.values()) {
            for (int dayOffset = 0; dayOffset < SEED_DAYS; dayOffset++) {
                dailyTemperatureJpaRepository.save(createDailyTemperature(grid, startDate.plusDays(dayOffset), dayOffset));
                dailyTemperatureCount++;
            }
        }

        int sunTimeCount = 0;
        for (int dayOffset = 0; dayOffset < SEED_DAYS; dayOffset++) {
            sunTimeJpaRepository.save(SunTimeEntity.builder()
                    .date(startDate.plusDays(dayOffset))
                    .sunrise(LocalTime.of(5, 18).plusMinutes(dayOffset))
                    .sunset(LocalTime.of(19, 47).minusMinutes(dayOffset))
                    .mountainEntity(mountain)
                    .build());
            sunTimeCount++;
        }

        return new DevForecastSeedResponse(
                startDate,
                endDate,
                grids.size(),
                1,
                forecastCount,
                dailyTemperatureCount,
                sunTimeCount
        );
    }

    @Transactional
    public DevForecastSeedResponse seedAll() {
        LocalDate startDate = LocalDate.now();
        LocalDate endDate = startDate.plusDays(SEED_DAYS - 1L);
        LocalDateTime startDateTime = startDate.atStartOfDay();
        LocalDateTime endDateTime = endDate.atTime(23, 59, 59);

        forecastJpaRepository.deleteAllByTypeAndDateTimeBetween(ForecastType.SHORT, startDateTime, endDateTime);
        dailyTemperatureJpaRepository.deleteAllByDateBetween(startDate, endDate);
        sunTimeJpaRepository.deleteAllByDateBetween(startDate, endDate);

        Map<Integer, GridEntity> grids = new LinkedHashMap<>();
        Map<Long, MountainEntity> mountains = new LinkedHashMap<>();
        for (MountainEntity mountain : mountainJpaRepository.findAllByOrderByNameAsc()) {
            if (mountain.getImageEntity() == null || !courseJpaRepository.existsByMountainEntityIdAndImageEntityIsNotNull(mountain.getId())) {
                continue;
            }
            mountains.put(mountain.getId(), mountain);
            addGrid(grids, mountain.getGridEntity());
            for (CourseEntity course : courseJpaRepository.findAllByMountainEntityIdOrderByNameAsc(mountain.getId())) {
                List<CoursePointEntity> points = coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(course.getId());
                if (!points.isEmpty()) {
                    addGrid(grids, points.get(0).getGridEntity());
                    addGrid(grids, points.get(points.size() - 1).getGridEntity());
                }
            }
        }

        int forecastCount = 0;
        for (GridEntity grid : grids.values()) {
            for (int hourOffset = 0; hourOffset < SEED_DAYS * HOURS_PER_DAY; hourOffset++) {
                forecastJpaRepository.save(createForecast(grid, startDateTime.plusHours(hourOffset), hourOffset));
                forecastCount++;
            }
        }

        int dailyTemperatureCount = 0;
        for (GridEntity grid : grids.values()) {
            for (int dayOffset = 0; dayOffset < SEED_DAYS; dayOffset++) {
                dailyTemperatureJpaRepository.save(createDailyTemperature(grid, startDate.plusDays(dayOffset), dayOffset));
                dailyTemperatureCount++;
            }
        }

        int sunTimeCount = 0;
        for (MountainEntity mountain : mountains.values()) {
            for (int dayOffset = 0; dayOffset < SEED_DAYS; dayOffset++) {
                sunTimeJpaRepository.save(SunTimeEntity.builder()
                        .date(startDate.plusDays(dayOffset))
                        .sunrise(LocalTime.of(5, 18).plusMinutes(dayOffset))
                        .sunset(LocalTime.of(19, 47).minusMinutes(dayOffset))
                        .mountainEntity(mountain)
                        .build());
                sunTimeCount++;
            }
        }

        return new DevForecastSeedResponse(
                startDate,
                endDate,
                grids.size(),
                mountains.size(),
                forecastCount,
                dailyTemperatureCount,
                sunTimeCount
        );
    }

    private Map<Integer, GridEntity> collectGrids(CourseEntity course, MountainEntity mountain) {
        Map<Integer, GridEntity> grids = new LinkedHashMap<>();
        addGrid(grids, mountain.getGridEntity());
        for (CoursePointEntity point : coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(course.getId())) {
            addGrid(grids, point.getGridEntity());
        }
        return grids;
    }

    private void addGrid(Map<Integer, GridEntity> grids, GridEntity grid) {
        if (grid != null && grid.getId() != null) {
            grids.putIfAbsent(grid.getId(), grid);
        }
    }

    private ForecastEntity createForecast(GridEntity grid, LocalDateTime dateTime, int hourOffset) {
        int hour = dateTime.getHour();
        boolean rainyWindow = hourOffset % 31 >= 15 && hourOffset % 31 <= 17;
        boolean cloudyWindow = hour >= 12 && hour <= 16;
        double temperature = roundOneDecimal(18.0 + (hour % 8) * 0.8 + (grid.getId() % 5));
        double windSpeed = roundOneDecimal(0.8 + (hourOffset % 6) * 0.45 + (grid.getId() % 9) * 0.35);
        double humidity = 55.0 + (hourOffset % 5) * 6.0;

        return ForecastEntity.builder()
                .gridEntity(grid)
                .type(ForecastType.SHORT)
                .dateTime(dateTime)
                .temperature(temperature)
                .precipitation(rainyWindow ? "1.0mm" : "0.0mm")
                .precipitationProbability(rainyWindow ? 65.0 : 10.0)
                .precipitationType(rainyWindow ? PrecipitationType.RAIN : PrecipitationType.NONE)
                .sky(rainyWindow ? Sky.OVERCAST : cloudyWindow ? Sky.CLOUDY : Sky.SUNNY)
                .humidity(humidity)
                .windDir(WindDirection.SW)
                .windSpeed(windSpeed)
                .snowAccumulation("0.0cm")
                .build();
    }

    private DailyTemperatureEntity createDailyTemperature(GridEntity grid, LocalDate date, int dayOffset) {
        return DailyTemperatureEntity.builder()
                .gridEntity(grid)
                .date(date)
                .lowestTemperature(15.0 + dayOffset)
                .highestTemperature(27.0 + dayOffset)
                .build();
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
