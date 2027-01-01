package org.example.todayup.forecast.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.example.todayup.ai.PackingForecastSnapshot;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.example.todayup.ai.service.PackingRecommendationService;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.forecast.domain.ApparentTemperature;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.entity.DailyTemperatureEntity;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.example.todayup.forecast.presentation.response.CourseCardSummaryResponse;
import org.example.todayup.forecast.presentation.response.CourseOptionResponse;
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.example.todayup.forecast.presentation.response.ForecastCardResponse;
import org.example.todayup.forecast.presentation.response.ForecastResponse;
import org.example.todayup.forecast.presentation.response.MountainCardResponse;
import org.example.todayup.forecast.presentation.response.SearchDateOptionResponse;
import org.example.todayup.forecast.presentation.response.WeatherMetricResponse;
import org.example.todayup.forecast.repository.DailyTemperatureJpaRepository;
import org.example.todayup.forecast.repository.ForecastJpaRepository;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.image.entity.ImageEntity;
import org.example.todayup.mountain.domain.SunTime;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.exception.MountainExceptionCode;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.CoursePointJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@RequiredArgsConstructor
public class ForecastService {

    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final double ASCENT_SPEED_KMH = 2.0;
    private static final double DESCENT_SPEED_KMH = 3.0;
    // 하산 길에서 다시 오르는 높이에 드는 시간. 독일 등산 시간 기준(DIN 33466)의 오르막 시간당 300m를 쓴다.
    private static final double CLIMB_METERS_PER_HOUR = 300.0;
    private static final long MAX_FORECAST_GAP_HOURS = 3;

    private final ForecastJpaRepository forecastJpaRepository;
    private final DailyTemperatureJpaRepository dailyTemperatureJpaRepository;
    private final MountainJpaRepository mountainJpaRepository;
    private final CourseJpaRepository courseJpaRepository;
    private final CoursePointJpaRepository coursePointJpaRepository;
    private final MidtermForecastService midtermForecastService;
    private final PackingRecommendationService packingRecommendationService;
    private final CourseForecastRedisCacheService courseForecastRedisCacheService;

    @Transactional(readOnly = true)
    public List<ForecastResponse> getForecasts(Integer gridId, ForecastType type) {
        if (type == ForecastType.MOUNTAIN) {
            return List.of();
        }
        return forecastJpaRepository.findAllByGridEntityIdAndTypeOrderByDateTimeAsc(gridId, type)
                .stream()
                .map(this::toForecastResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ForecastResponse> getMountainForecast(Long mountainId) {
        MountainEntity mountain = mountainJpaRepository.findById(mountainId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.MOUNTAIN_NOT_FOUND));
        GridEntity grid = mountain.getGridEntity();
        if (grid == null) {
            return List.of();
        }
        return getForecasts(grid.getId(), ForecastType.SHORT);
    }

    @Transactional(readOnly = true)
    public List<MountainCardResponse> getMountainCards() {
        List<MountainEntity> mountains = mountainJpaRepository.findAllForCards();
        Map<Integer, ForecastEntity> forecasts = findCurrentForecasts(mountains, LocalDateTime.now());
        return mountains.stream()
                .map(mountain -> toMountainCard(mountain, forecasts))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CourseOptionResponse> getCourseOptions(Long mountainId) {
        if (!mountainJpaRepository.existsById(mountainId)) {
            throw new TodayUpException(MountainExceptionCode.MOUNTAIN_NOT_FOUND);
        }
        return courseJpaRepository.findAllByMountainEntityIdAndImageEntityIsNotNullOrderByNameAsc(mountainId)
                .stream()
                .map(course -> new CourseOptionResponse(course.getId(), course.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public CourseCardSummaryResponse getCourseCardSummary(Long courseId, LocalDate date) {
        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        MountainEntity mountain = course.getMountainEntity();
        SunTime sunTime = calculateSunTime(mountain, date == null ? LocalDate.now() : date);

        return new CourseCardSummaryResponse(
                mountain.getId(),
                mountain.getName(),
                getImageUrl(mountain.getImageEntity()),
                course.getId(),
                course.getName(),
                getImageUrl(course.getImageEntity()),
                course.getTotalDistance(),
                course.getTotalDuration(),
                sunTime == null ? null : sunTime.sunrise(),
                sunTime == null ? null : sunTime.sunset()
        );
    }

    public List<SearchDateOptionResponse> getSearchDateOptions(LocalDate baseDate) {
        LocalDate startDate = baseDate == null ? LocalDate.now() : baseDate;
        return List.of(
                new SearchDateOptionResponse(startDate, "오늘"),
                new SearchDateOptionResponse(startDate.plusDays(1), "내일"),
                new SearchDateOptionResponse(startDate.plusDays(2), "모레"),
                new SearchDateOptionResponse(startDate.plusDays(3), "3일 후")
        );
    }

    @Transactional(readOnly = true)
    public CourseForecastResponse getCourseForecast(Long courseId, LocalDateTime startDateTime) {
        LocalDateTime normalizedStartDateTime = normalizeStartDateTime(startDateTime);
        Optional<CourseForecastResponse> cachedResponse = courseForecastRedisCacheService.find(
                courseId,
                normalizedStartDateTime
        );
        if (cachedResponse.isPresent()) {
            return cachedResponse.get();
        }

        if (courseForecastRedisCacheService.stampedeLockEnabled()) {
            String requestId = courseForecastRedisCacheService.createLockRequestId();
            if (courseForecastRedisCacheService.tryAcquireLock(
                    courseId,
                    normalizedStartDateTime,
                    requestId
            )) {
                try {
                    CourseForecastResponse response = createCourseForecastResponse(courseId, normalizedStartDateTime);
                    courseForecastRedisCacheService.put(courseId, normalizedStartDateTime, response);
                    return response;
                } finally {
                    courseForecastRedisCacheService.releaseLock(
                            courseId,
                            normalizedStartDateTime,
                            requestId
                    );
                }
            }

            Optional<CourseForecastResponse> waitedResponse = courseForecastRedisCacheService.waitForValue(
                    courseId,
                    normalizedStartDateTime
            );
            if (waitedResponse.isPresent()) {
                return waitedResponse.get();
            }
        }

        CourseForecastResponse response = createCourseForecastResponse(courseId, normalizedStartDateTime);
        courseForecastRedisCacheService.put(courseId, normalizedStartDateTime, response);
        return response;
    }

    private CourseForecastResponse createCourseForecastResponse(Long courseId, LocalDateTime startDateTime) {
        CourseForecastContext context = createCourseForecastContext(courseId, startDateTime);

        return new CourseForecastResponse(
                context.startCard(),
                context.arrivalCard(),
                context.descentCard(),
                context.course().getAltitude(),
                createRecommendComment(context.orderedForecasts()),
                context.mountain().getId(),
                context.mountain().getName(),
                context.course().getId(),
                context.course().getName(),
                getImageUrl(context.course().getImageEntity()),
                getImageUrl(context.mountain().getImageEntity()),
                context.startAt(),
                context.arrivalAt(),
                context.descentAt(),
                context.sunTime() == null ? null : context.sunTime().sunrise(),
                context.sunTime() == null ? null : context.sunTime().sunset(),
                context.hourlyForecasts(),
                null,
                context.hasForecast()
                        ? null
                        : midtermForecastService.find(context.course(), context.startAt(), context.descentAt())
        );
    }

    @Transactional(readOnly = true)
    public PackingRecommendationResponse getPackingRecommendation(Long courseId, LocalDateTime startDateTime) {
        CourseForecastContext context = createCourseForecastContext(courseId, startDateTime);

        return packingRecommendationService.recommend(
                createPackingRecommendationRequest(
                        context.course(),
                        context.mountain(),
                        context.startAt(),
                        context.startCard(),
                        context.arrivalCard(),
                        context.descentCard()
                )
        );
    }

    @Transactional(readOnly = true)
    public SseEmitter streamPackingRecommendation(Long courseId, LocalDateTime startDateTime) {
        CourseForecastContext context = createCourseForecastContext(courseId, startDateTime);

        return packingRecommendationService.stream(
                createPackingRecommendationRequest(
                        context.course(),
                        context.mountain(),
                        context.startAt(),
                        context.startCard(),
                        context.arrivalCard(),
                        context.descentCard()
                )
        );
    }

    /** 예보를 찾지 않고 산행 시각만 구한다. */
    @Transactional(readOnly = true)
    public HikingSchedule getHikingSchedule(Long courseId, LocalDateTime startDateTime) {
        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        return createHikingSchedule(
                course,
                coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(courseId),
                startDateTime
        );
    }

    private HikingSchedule createHikingSchedule(
            CourseEntity course,
            List<CoursePointEntity> coursePoints,
            LocalDateTime startDateTime
    ) {
        LocalDateTime startAt = normalizeStartDateTime(startDateTime);
        HikingTime hikingTime = estimateHikingTime(course, coursePoints);
        LocalDateTime arrivalAt = startAt.plusMinutes(hikingTime.arrivalMinutes());
        return new HikingSchedule(startAt, arrivalAt, arrivalAt.plusMinutes(hikingTime.descentMinutes()));
    }

    private CourseForecastContext createCourseForecastContext(Long courseId, LocalDateTime startDateTime) {
        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        MountainEntity mountain = course.getMountainEntity();
        List<CoursePointEntity> coursePoints = coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(courseId);
        HikingSchedule schedule = createHikingSchedule(course, coursePoints, startDateTime);
        LocalDateTime startAt = schedule.startAt();
        LocalDateTime arrivalAt = schedule.arrivalAt();
        LocalDateTime descentAt = schedule.descentAt();

        GridEntity surfaceGrid = findSurfaceGrid(coursePoints, mountain);
        GridEntity summitGrid = findSummitGrid(course, coursePoints, mountain);
        GridEntity descentGrid = findDescentGrid(course, coursePoints, surfaceGrid);
        List<Integer> gridIds = Stream.of(surfaceGrid, summitGrid, descentGrid)
                .filter(Objects::nonNull)
                .map(GridEntity::getId)
                .distinct()
                .toList();

        List<ForecastEntity> allForecasts = gridIds.isEmpty()
                ? List.of()
                : forecastJpaRepository.findAllByGridEntityIdInAndTypeOrderByDateTimeAsc(gridIds, ForecastType.SHORT);

        List<ForecastEntity> surfaceForecasts = filterByGrid(allForecasts, surfaceGrid);
        List<ForecastEntity> summitForecasts = filterByGrid(allForecasts, summitGrid);
        List<ForecastEntity> descentForecasts = filterByGrid(allForecasts, descentGrid);
        List<ForecastEntity> orderedForecasts = allForecasts.stream()
                .sorted(Comparator.comparing(ForecastEntity::getDateTime))
                .toList();
        List<ForecastResponse> hourlyForecasts = surfaceForecasts.stream()
                .filter(forecast -> !forecast.getDateTime().isBefore(startAt))
                .filter(forecast -> !forecast.getDateTime().isAfter(descentAt.plusHours(1)))
                .map(this::toForecastResponse)
                .toList();

        ForecastEntity startForecast = findForecastAtOrAfter(surfaceForecasts, startAt);
        ForecastEntity arrivalForecast = findForecastAtOrAfter(summitForecasts, arrivalAt);
        ForecastEntity descentForecast = findForecastAtOrAfter(descentForecasts, descentAt);
        SunTime sunTime = calculateSunTime(mountain, startAt.toLocalDate());
        DailyTemperatureEntity dailyTemperature = findDailyTemperature(surfaceGrid, startAt.toLocalDate()).orElse(null);

        ForecastCardResponse startCard = toForecastCard("출발", startForecast, sunTime, dailyTemperature);
        ForecastCardResponse arrivalCard = toForecastCard("정상", arrivalForecast, sunTime, dailyTemperature);
        ForecastCardResponse descentCard = toForecastCard("하산", descentForecast, sunTime, dailyTemperature);

        return new CourseForecastContext(
                course,
                mountain,
                startAt,
                arrivalAt,
                descentAt,
                startCard,
                arrivalCard,
                descentCard,
                sunTime,
                orderedForecasts,
                hourlyForecasts,
                surfaceGrid,
                summitGrid
        );
    }

    private record CourseForecastContext(
            CourseEntity course,
            MountainEntity mountain,
            LocalDateTime startAt,
            LocalDateTime arrivalAt,
            LocalDateTime descentAt,
            ForecastCardResponse startCard,
            ForecastCardResponse arrivalCard,
            ForecastCardResponse descentCard,
            SunTime sunTime,
            List<ForecastEntity> orderedForecasts,
            List<ForecastResponse> hourlyForecasts,
            GridEntity surfaceGrid,
            GridEntity summitGrid
    ) {
        private boolean hasForecast() {
            return startCard != null || arrivalCard != null || descentCard != null;
        }
    }

    private PackingRecommendationRequest createPackingRecommendationRequest(
            CourseEntity course,
            MountainEntity mountain,
            LocalDateTime startAt,
            ForecastCardResponse startCard,
            ForecastCardResponse arrivalCard,
            ForecastCardResponse descentCard
    ) {
        return new PackingRecommendationRequest(
                course.getId(),
                mountain.getName(),
                course.getName(),
                course.getAltitude(),
                course.getTotalDistance(),
                course.getTotalDuration(),
                startAt,
                toPackingForecastSnapshot(startCard),
                toPackingForecastSnapshot(arrivalCard),
                toPackingForecastSnapshot(descentCard)
        );
    }

    private PackingForecastSnapshot toPackingForecastSnapshot(ForecastCardResponse card) {
        if (card == null) {
            return null;
        }
        return new PackingForecastSnapshot(
                card.title(),
                card.dateTime(),
                card.hikingActivity(),
                card.temperature(),
                card.apparentTemperature(),
                card.precipitation(),
                card.precipitationType() == null ? null : card.precipitationType().name(),
                card.skyDescription(),
                card.windSpeed(),
                card.humidity()
        );
    }

    private ForecastResponse toForecastResponse(ForecastEntity forecast) {
        return new ForecastResponse(
                forecast.getDateTime(),
                forecast.getTemperature(),
                forecast.getPrecipitation(),
                forecast.getPrecipitationProbability(),
                forecast.getPrecipitationType(),
                forecast.getSky(),
                forecast.getHumidity(),
                forecast.getWindSpeed()
        );
    }

    private MountainCardResponse toMountainCard(MountainEntity mountain, Map<Integer, ForecastEntity> forecasts) {
        GridEntity grid = mountain.getGridEntity();
        ForecastEntity forecast = grid == null ? null : forecasts.get(grid.getId());

        WeatherMetricResponse weatherMetric = forecast == null
                ? null
                : new WeatherMetricResponse(
                forecast.getDateTime(),
                forecast.getPrecipitationType(),
                forecast.getPrecipitationType().description(),
                forecast.getSky(),
                forecast.getTemperature(),
                forecast.getWindSpeed(),
                forecast.getPrecipitation(),
                forecast.getPrecipitationProbability(),
                forecast.getHumidity()
        );
        return new MountainCardResponse(
                mountain.getId(),
                mountain.getName(),
                getImageUrl(mountain.getImageEntity()),
                mountain.getDescription(),
                weatherMetric
        );
    }

    // 산마다 조회하지 않도록 모든 구역의 예보를 한 번에 가져와 구역 번호로 담는다.
    // 현재 시각 이후 가장 가까운 예보를 쓰고, 없으면 저장된 예보 중 가장 최근 것을 쓴다.
    private Map<Integer, ForecastEntity> findCurrentForecasts(List<MountainEntity> mountains, LocalDateTime now) {
        Set<Integer> gridIds = mountains.stream()
                .map(MountainEntity::getGridEntity)
                .filter(Objects::nonNull)
                .map(GridEntity::getId)
                .collect(Collectors.toSet());
        if (gridIds.isEmpty()) {
            return Map.of();
        }

        Map<Integer, ForecastEntity> forecasts = new HashMap<>();
        forecastJpaRepository.findNearestByGridIds(gridIds, ForecastType.SHORT, now)
                .forEach(forecast -> forecasts.put(forecast.getGridEntity().getId(), forecast));

        gridIds.removeAll(forecasts.keySet());
        if (!gridIds.isEmpty()) {
            forecastJpaRepository.findLatestByGridIds(gridIds, ForecastType.SHORT)
                    .forEach(forecast -> forecasts.put(forecast.getGridEntity().getId(), forecast));
        }
        return forecasts;
    }

    private ForecastCardResponse toForecastCard(
            String title,
            ForecastEntity forecast,
            SunTime sunTime,
            DailyTemperatureEntity dailyTemperature
    ) {
        if (forecast == null) {
            return null;
        }

        double temperature = forecast.getTemperature();
        double windSpeed = forecast.getWindSpeed();
        double apparentTemperature = ApparentTemperature.calculate(
                forecast.getDateTime().toLocalDate(),
                temperature,
                windSpeed,
                forecast.getHumidity()
        );
        return new ForecastCardResponse(
                title,
                forecast.getDateTime(),
                createHikingActivity(forecast, temperature, windSpeed),
                temperature,
                apparentTemperature,
                createTemperatureDescription(temperature),
                forecast.getPrecipitation(),
                forecast.getPrecipitationProbability(),
                createProbabilityDescription(forecast),
                forecast.getPrecipitationType(),
                forecast.getPrecipitationType().description(),
                forecast.getSky(),
                forecast.getSky().description(),
                windSpeed,
                createWindSpeedDescription(windSpeed),
                forecast.getHumidity(),
                createHumidityDescription(forecast.getHumidity()),
                dailyTemperature == null ? null : dailyTemperature.getHighestTemperature(),
                dailyTemperature == null ? null : dailyTemperature.getLowestTemperature(),
                forecast.getWindDir().description(),
                sunTime == null ? null : sunTime.sunrise(),
                sunTime == null ? null : sunTime.sunset()
        );
    }

    private LocalDateTime normalizeStartDateTime(LocalDateTime startDateTime) {
        LocalDateTime target = startDateTime == null ? LocalDateTime.now() : startDateTime;
        return target.withSecond(0).withNano(0);
    }

    private HikingTime estimateHikingTime(CourseEntity course, List<CoursePointEntity> points) {
        double distanceKm = calculateRouteDistanceKm(points);
        if (distanceKm <= 0.0) {
            distanceKm = course.getTotalDistance();
        }

        if (distanceKm <= 0.0) {
            long fallbackTotalMinutes = Math.max(1L, Math.round(course.getTotalDuration() * 60.0));
            return new HikingTime(
                    Math.max(1L, Math.round(fallbackTotalMinutes / 2.0)),
                    Math.max(1L, Math.round(fallbackTotalMinutes / 2.0))
            );
        }

        // 순환·종주 코스는 최고점까지 오르고, 최고점 뒤 남은 경로로 내려간다.
        // 남은 경로에서 능선을 다시 오르는 높이만큼 하산 시간을 더한다.
        if (Boolean.TRUE.equals(course.getDescendsAlongRoute())
                && course.getDistanceToHighestKm() != null
                && course.getDistanceToHighestKm() > 0.0
                && course.getDistanceToHighestKm() < distanceKm) {
            double ascentKm = course.getDistanceToHighestKm();
            double descentKm = distanceKm - ascentKm;
            int climbMeters = course.getDescentClimbMeters() == null ? 0 : course.getDescentClimbMeters();
            double descentHours = descentKm / DESCENT_SPEED_KMH + climbMeters / CLIMB_METERS_PER_HOUR;
            return new HikingTime(
                    Math.max(1L, Math.round(ascentKm / ASCENT_SPEED_KMH * 60.0)),
                    Math.max(1L, Math.round(descentHours * 60.0))
            );
        }

        // 그 밖의 코스는 경로 전체가 오르는 길이고, 같은 길로 내려온다.
        long arrivalMinutes = Math.max(1L, Math.round(distanceKm / ASCENT_SPEED_KMH * 60.0));
        long descentMinutes = Math.max(1L, Math.round(distanceKm / DESCENT_SPEED_KMH * 60.0));
        return new HikingTime(arrivalMinutes, descentMinutes);
    }

    private double calculateRouteDistanceKm(List<CoursePointEntity> points) {
        double distanceKm = 0.0;
        for (int i = 1; i < points.size(); i++) {
            CoursePointEntity previous = points.get(i - 1);
            CoursePointEntity current = points.get(i);
            distanceKm += calculateDistanceKm(
                    previous.getLatitude(),
                    previous.getLongitude(),
                    current.getLatitude(),
                    current.getLongitude()
            );
        }
        return distanceKm;
    }

    private double calculateDistanceKm(double startLatitude, double startLongitude, double endLatitude, double endLongitude) {
        double startLatRad = Math.toRadians(startLatitude);
        double endLatRad = Math.toRadians(endLatitude);
        double deltaLatRad = Math.toRadians(endLatitude - startLatitude);
        double deltaLonRad = Math.toRadians(endLongitude - startLongitude);

        double a = Math.sin(deltaLatRad / 2.0) * Math.sin(deltaLatRad / 2.0)
                + Math.cos(startLatRad) * Math.cos(endLatRad)
                * Math.sin(deltaLonRad / 2.0) * Math.sin(deltaLonRad / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return EARTH_RADIUS_KM * c;
    }

    private record HikingTime(long arrivalMinutes, long descentMinutes) {
    }

    private GridEntity findSurfaceGrid(List<CoursePointEntity> points, MountainEntity mountain) {
        return points.stream()
                .map(CoursePointEntity::getGridEntity)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(mountain.getGridEntity());
    }

    // 하산 카드는 내려와 닿는 곳의 구역을 쓴다. 순환·종주 코스는 경로 끝, 나머지는 출발점이다.
    private GridEntity findDescentGrid(CourseEntity course, List<CoursePointEntity> points, GridEntity surfaceGrid) {
        if (!Boolean.TRUE.equals(course.getDescendsAlongRoute())) {
            return surfaceGrid;
        }
        return points.stream()
                .map(CoursePointEntity::getGridEntity)
                .filter(Objects::nonNull)
                .reduce((previous, current) -> current)
                .orElse(surfaceGrid);
    }

    // 정상 카드는 코스의 최고점 구역을 쓴다. 정상을 지나는 코스는 그 최고점이 정상이다.
    private GridEntity findSummitGrid(CourseEntity course, List<CoursePointEntity> points, MountainEntity mountain) {
        if (course.getHighestGridEntity() != null) {
            return course.getHighestGridEntity();
        }
        if (mountain.getGridEntity() != null) {
            return mountain.getGridEntity();
        }
        return points.stream()
                .map(CoursePointEntity::getGridEntity)
                .filter(Objects::nonNull)
                .reduce((previous, current) -> current)
                .orElse(null);
    }

    private List<ForecastEntity> filterByGrid(List<ForecastEntity> forecasts, GridEntity grid) {
        if (grid == null) {
            return List.of();
        }
        return forecasts.stream()
                .filter(forecast -> forecast.getGridEntity() != null)
                .filter(forecast -> grid.getId().equals(forecast.getGridEntity().getId()))
                .sorted(Comparator.comparing(ForecastEntity::getDateTime))
                .toList();
    }

    // 먼 날짜의 예보는 3시간 간격으로 온다. 그보다 떨어진 예보는 다른 시각의 날씨이므로 쓰지 않는다.
    private ForecastEntity findForecastAtOrAfter(List<ForecastEntity> forecasts, LocalDateTime targetDateTime) {
        LocalDateTime limit = targetDateTime.plusHours(MAX_FORECAST_GAP_HOURS);
        return forecasts.stream()
                .filter(forecast -> !forecast.getDateTime().isBefore(targetDateTime))
                .filter(forecast -> !forecast.getDateTime().isAfter(limit))
                .findFirst()
                .orElse(null);
    }

    private String createRecommendComment(List<ForecastEntity> forecasts) {
        if (forecasts.isEmpty()) {
            return "저장된 예보 데이터가 없습니다.";
        }
        boolean hasRain = forecasts.stream().anyMatch(forecast -> forecast.getPrecipitationType() != PrecipitationType.NONE);
        boolean hasStrongWind = forecasts.stream().anyMatch(forecast -> forecast.getWindSpeed() >= 8.0);
        if (hasRain && hasStrongWind) {
            return "비와 강한 바람이 예상됩니다. 산행 일정을 보수적으로 잡아주세요.";
        }
        if (hasRain) {
            return "강수 예보가 있습니다. 방수 장비와 미끄럼 대비가 필요합니다.";
        }
        if (hasStrongWind) {
            return "바람이 강한 시간대가 있습니다. 능선 구간에서 주의하세요.";
        }
        return "저장된 단기 예보 기준으로 산행 가능한 날씨입니다.";
    }

    private String createHikingActivity(ForecastEntity forecast, double temperature, double windSpeed) {
        if (forecast.getPrecipitationType().code() > 0 || windSpeed >= 8.0 || temperature <= -5.0) {
            return "나쁨";
        }
        if (windSpeed >= 4.0 || forecast.getHumidity() >= 85.0 || temperature <= 5.0 || temperature >= 30.0) {
            return "보통";
        }
        return "좋음";
    }

    private String createProbabilityDescription(ForecastEntity forecast) {
        if (forecast.getPrecipitationProbability() == null) {
            return "강수확률 정보 없음";
        }
        if (forecast.getPrecipitationProbability() <= 0.0) {
            return "강수 가능성 낮음";
        }
        return "강수확률 " + forecast.getPrecipitationProbability() + "%";
    }

    private String createWindSpeedDescription(double windSpeed) {
        if (windSpeed >= 8.0) {
            return "강한 바람";
        }
        if (windSpeed >= 4.0) {
            return "약간 강한 바람";
        }
        return "약한 바람";
    }

    private String createHumidityDescription(double humidity) {
        if (humidity >= 85.0) {
            return "습도가 높음";
        }
        if (humidity <= 35.0) {
            return "건조함";
        }
        return "쾌적한 습도";
    }

    private String createTemperatureDescription(double temperature) {
        if (temperature <= 0.0) {
            return "기온이 낮아 보온 장비가 필요합니다.";
        }
        if (temperature >= 30.0) {
            return "기온이 높아 탈수와 온열 질환에 주의하세요.";
        }
        return "산행하기 무난한 기온입니다.";
    }

    private SunTime calculateSunTime(MountainEntity mountain, LocalDate date) {
        if (mountain.getLatitude() == null || mountain.getLongitude() == null) {
            return null;
        }
        return SunTime.of(date, mountain.getLatitude(), mountain.getLongitude());
    }

    private Optional<DailyTemperatureEntity> findDailyTemperature(GridEntity grid, LocalDate date) {
        if (grid == null || grid.getId() == null) {
            return Optional.empty();
        }
        return dailyTemperatureJpaRepository.findFirstByGridEntityIdAndDate(grid.getId(), date);
    }

    private String getImageUrl(ImageEntity image) {
        if (image == null) {
            return null;
        }
        return image.getImageUrl();
    }
}
