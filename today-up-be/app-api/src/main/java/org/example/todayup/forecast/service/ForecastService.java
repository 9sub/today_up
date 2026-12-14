package org.example.todayup.forecast.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.example.todayup.ai.PackingForecastSnapshot;
import org.example.todayup.ai.PackingRecommendationRequest;
import org.example.todayup.ai.PackingRecommendationResponse;
import org.example.todayup.ai.service.PackingRecommendationService;
import org.example.todayup.exception.TodayUpException;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@RequiredArgsConstructor
public class ForecastService {

    private static final double STANDARD_TEMPERATURE_LAPSE_RATE = 0.0065;
    private static final double DEACON_EXPONENT = 0.14;
    private static final double STANDARD_WIND_MEASUREMENT_HEIGHT = 10.0;
    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final double ASCENT_SPEED_KMH = 2.0;
    private static final double DESCENT_SPEED_KMH = 3.0;

    private final ForecastJpaRepository forecastJpaRepository;
    private final DailyTemperatureJpaRepository dailyTemperatureJpaRepository;
    private final MountainJpaRepository mountainJpaRepository;
    private final CourseJpaRepository courseJpaRepository;
    private final CoursePointJpaRepository coursePointJpaRepository;
    private final SunTimeJpaRepository sunTimeJpaRepository;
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
        return mountainJpaRepository.findAllByOrderByNameAsc().stream()
                .filter(mountain -> mountain.getImageEntity() != null)
                .filter(mountain -> courseJpaRepository.existsByMountainEntityIdAndImageEntityIsNotNull(mountain.getId()))
                .map(this::toMountainCard)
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
        SunTimeEntity sunTime = findSunTime(mountain, date == null ? LocalDate.now() : date).orElse(null);

        return new CourseCardSummaryResponse(
                mountain.getId(),
                mountain.getName(),
                getImageUrl(mountain.getImageEntity()),
                course.getId(),
                course.getName(),
                getImageUrl(course.getImageEntity()),
                course.getTotalDistance(),
                course.getTotalDuration(),
                sunTime == null ? null : sunTime.getSunrise(),
                sunTime == null ? null : sunTime.getSunset()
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
    public CourseForecastResponse getCourseForecast(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        LocalDateTime normalizedStartDateTime = normalizeStartDateTime(startDateTime);
        Optional<CourseForecastResponse> cachedResponse = courseForecastRedisCacheService.find(
                courseId,
                normalizedStartDateTime,
                altitudeCorrection
        );
        if (cachedResponse.isPresent()) {
            return cachedResponse.get();
        }

        if (courseForecastRedisCacheService.stampedeLockEnabled()) {
            String requestId = courseForecastRedisCacheService.createLockRequestId();
            if (courseForecastRedisCacheService.tryAcquireLock(
                    courseId,
                    normalizedStartDateTime,
                    altitudeCorrection,
                    requestId
            )) {
                try {
                    CourseForecastResponse response = createCourseForecastResponse(courseId, normalizedStartDateTime, altitudeCorrection);
                    courseForecastRedisCacheService.put(courseId, normalizedStartDateTime, altitudeCorrection, response);
                    return response;
                } finally {
                    courseForecastRedisCacheService.releaseLock(
                            courseId,
                            normalizedStartDateTime,
                            altitudeCorrection,
                            requestId
                    );
                }
            }

            Optional<CourseForecastResponse> waitedResponse = courseForecastRedisCacheService.waitForValue(
                    courseId,
                    normalizedStartDateTime,
                    altitudeCorrection
            );
            if (waitedResponse.isPresent()) {
                return waitedResponse.get();
            }
        }

        CourseForecastResponse response = createCourseForecastResponse(courseId, normalizedStartDateTime, altitudeCorrection);
        courseForecastRedisCacheService.put(courseId, normalizedStartDateTime, altitudeCorrection, response);
        return response;
    }

    private CourseForecastResponse createCourseForecastResponse(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        CourseForecastContext context = createCourseForecastContext(courseId, startDateTime);
        AltitudeAdjustment arrivalAdjustment = createAltitudeAdjustment(context.arrivalForecast(), context.course().getAltitude());
        ForecastCardResponse adjustedArrivalCard = toForecastCard(
                "고도 보정 정상",
                context.arrivalForecast(),
                context.sunTime(),
                context.dailyTemperature(),
                arrivalAdjustment
        );

        return new CourseForecastResponse(
                context.startCard(),
                context.arrivalCard(),
                adjustedArrivalCard,
                context.descentCard(),
                context.course().getAltitude(),
                createRecommendComment(context.orderedForecasts()),
                createAdjustedRecommendComment(context.arrivalForecast(), arrivalAdjustment),
                context.mountain().getId(),
                context.mountain().getName(),
                context.course().getId(),
                context.course().getName(),
                getImageUrl(context.course().getImageEntity()),
                getImageUrl(context.mountain().getImageEntity()),
                context.startAt(),
                context.arrivalAt(),
                context.descentAt(),
                context.sunTime() == null ? null : context.sunTime().getSunrise(),
                context.sunTime() == null ? null : context.sunTime().getSunset(),
                altitudeCorrection,
                context.hourlyForecasts(),
                null
        );
    }

    @Transactional(readOnly = true)
    public PackingRecommendationResponse getPackingRecommendation(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        CourseForecastContext context = createCourseForecastContext(courseId, startDateTime);
        AltitudeAdjustment arrivalAdjustment = createAltitudeAdjustment(context.arrivalForecast(), context.course().getAltitude());
        ForecastCardResponse adjustedArrivalCard = toForecastCard(
                "고도 보정 정상",
                context.arrivalForecast(),
                context.sunTime(),
                context.dailyTemperature(),
                arrivalAdjustment
        );
        ForecastCardResponse packingArrivalCard = altitudeCorrection ? adjustedArrivalCard : context.arrivalCard();

        return packingRecommendationService.recommend(
                createPackingRecommendationRequest(
                        context.course(),
                        context.mountain(),
                        context.startAt(),
                        altitudeCorrection,
                        context.startCard(),
                        packingArrivalCard,
                        context.descentCard()
                )
        );
    }

    @Transactional(readOnly = true)
    public SseEmitter streamPackingRecommendation(Long courseId, LocalDateTime startDateTime, boolean altitudeCorrection) {
        CourseForecastContext context = createCourseForecastContext(courseId, startDateTime);
        AltitudeAdjustment arrivalAdjustment = createAltitudeAdjustment(context.arrivalForecast(), context.course().getAltitude());
        ForecastCardResponse adjustedArrivalCard = toForecastCard(
                "고도 보정 정상",
                context.arrivalForecast(),
                context.sunTime(),
                context.dailyTemperature(),
                arrivalAdjustment
        );
        ForecastCardResponse packingArrivalCard = altitudeCorrection ? adjustedArrivalCard : context.arrivalCard();

        return packingRecommendationService.stream(
                createPackingRecommendationRequest(
                        context.course(),
                        context.mountain(),
                        context.startAt(),
                        altitudeCorrection,
                        context.startCard(),
                        packingArrivalCard,
                        context.descentCard()
                )
        );
    }

    private CourseForecastContext createCourseForecastContext(Long courseId, LocalDateTime startDateTime) {
        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        MountainEntity mountain = course.getMountainEntity();
        LocalDateTime startAt = normalizeStartDateTime(startDateTime);
        List<CoursePointEntity> coursePoints = coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(courseId);
        HikingTime hikingTime = estimateHikingTime(course, coursePoints);
        LocalDateTime arrivalAt = startAt.plusMinutes(hikingTime.arrivalMinutes());
        LocalDateTime descentAt = arrivalAt.plusMinutes(hikingTime.descentMinutes());

        GridEntity surfaceGrid = findSurfaceGrid(coursePoints, mountain);
        GridEntity summitGrid = findSummitGrid(coursePoints, mountain);
        List<Integer> gridIds = Stream.of(surfaceGrid, summitGrid)
                .filter(Objects::nonNull)
                .map(GridEntity::getId)
                .distinct()
                .toList();

        List<ForecastEntity> allForecasts = gridIds.isEmpty()
                ? List.of()
                : forecastJpaRepository.findAllByGridEntityIdInAndTypeOrderByDateTimeAsc(gridIds, ForecastType.SHORT);

        List<ForecastEntity> surfaceForecasts = filterByGrid(allForecasts, surfaceGrid);
        List<ForecastEntity> summitForecasts = filterByGrid(allForecasts, summitGrid);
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
        ForecastEntity descentForecast = findForecastAtOrAfter(surfaceForecasts, descentAt);
        SunTimeEntity sunTime = findSunTime(mountain, startAt.toLocalDate()).orElse(null);
        DailyTemperatureEntity dailyTemperature = findDailyTemperature(surfaceGrid, startAt.toLocalDate()).orElse(null);

        ForecastCardResponse startCard = toForecastCard("출발", startForecast, sunTime, dailyTemperature, AltitudeAdjustment.none());
        ForecastCardResponse arrivalCard = toForecastCard("정상", arrivalForecast, sunTime, dailyTemperature, AltitudeAdjustment.none());
        ForecastCardResponse descentCard = toForecastCard("하산", descentForecast, sunTime, dailyTemperature, AltitudeAdjustment.none());

        return new CourseForecastContext(
                course,
                mountain,
                startAt,
                arrivalAt,
                descentAt,
                startCard,
                arrivalCard,
                descentCard,
                arrivalForecast,
                sunTime,
                dailyTemperature,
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
            ForecastEntity arrivalForecast,
            SunTimeEntity sunTime,
            DailyTemperatureEntity dailyTemperature,
            List<ForecastEntity> orderedForecasts,
            List<ForecastResponse> hourlyForecasts,
            GridEntity surfaceGrid,
            GridEntity summitGrid
    ) {
    }

    private PackingRecommendationRequest createPackingRecommendationRequest(
            CourseEntity course,
            MountainEntity mountain,
            LocalDateTime startAt,
            boolean altitudeCorrection,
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
                altitudeCorrection,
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

    private MountainCardResponse toMountainCard(MountainEntity mountain) {
        GridEntity grid = mountain.getGridEntity();
        ForecastEntity forecast = grid == null
                ? null
                : findCurrentForecast(grid.getId(), LocalDateTime.now()).orElse(null);

        WeatherMetricResponse weatherMetric = forecast == null
                ? null
                : new WeatherMetricResponse(
                forecast.getPrecipitationType(),
                forecast.getSky(),
                forecast.getTemperature(),
                applyTemperatureLapseRate(forecast.getTemperature(), mountain.getAltitude()),
                forecast.getWindSpeed(),
                applyDeaconWindProfile(forecast.getWindSpeed(), mountain.getAltitude())
        );
        return new MountainCardResponse(
                mountain.getId(),
                mountain.getName(),
                getImageUrl(mountain.getImageEntity()),
                mountain.getDescription(),
                weatherMetric
        );
    }

    // 현재 시각 이후 가장 가까운 예보를 쓰고, 없으면 저장된 예보 중 가장 최근 것을 쓴다.
    private Optional<ForecastEntity> findCurrentForecast(Integer gridId, LocalDateTime now) {
        return forecastJpaRepository
                .findFirstByGridEntityIdAndTypeAndDateTimeGreaterThanEqualOrderByDateTimeAsc(gridId, ForecastType.SHORT, now)
                .or(() -> forecastJpaRepository.findFirstByGridEntityIdAndTypeOrderByDateTimeDesc(gridId, ForecastType.SHORT));
    }

    private ForecastCardResponse toForecastCard(
            String title,
            ForecastEntity forecast,
            SunTimeEntity sunTime,
            DailyTemperatureEntity dailyTemperature,
            AltitudeAdjustment altitudeAdjustment
    ) {
        if (forecast == null) {
            return null;
        }

        double displayTemperature = altitudeAdjustment.hasValue()
                ? altitudeAdjustment.temperature()
                : forecast.getTemperature();
        double displayWindSpeed = altitudeAdjustment.hasValue()
                ? altitudeAdjustment.windSpeed()
                : forecast.getWindSpeed();
        double apparentTemperature = calculateApparentTemperature(displayTemperature, displayWindSpeed, forecast.getHumidity());
        return new ForecastCardResponse(
                title,
                forecast.getDateTime(),
                createHikingActivity(forecast, displayTemperature, displayWindSpeed),
                displayTemperature,
                apparentTemperature,
                createTemperatureDescription(displayTemperature),
                forecast.getPrecipitation(),
                createProbabilityDescription(forecast),
                forecast.getPrecipitationType(),
                forecast.getSky(),
                forecast.getSky().description(),
                displayWindSpeed,
                createWindSpeedDescription(displayWindSpeed),
                forecast.getHumidity(),
                createHumidityDescription(forecast.getHumidity()),
                dailyTemperature == null ? forecast.getTemperature() : dailyTemperature.getHighestTemperature(),
                dailyTemperature == null ? forecast.getTemperature() : dailyTemperature.getLowestTemperature(),
                forecast.getWindDir().description(),
                sunTime == null ? null : sunTime.getSunrise(),
                sunTime == null ? null : sunTime.getSunset(),
                altitudeAdjustment.hasValue() ? altitudeAdjustment.temperature() : null,
                altitudeAdjustment.hasValue() ? altitudeAdjustment.windSpeed() : null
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

    private GridEntity findSummitGrid(List<CoursePointEntity> points, MountainEntity mountain) {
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

    private ForecastEntity findForecastAtOrAfter(List<ForecastEntity> forecasts, LocalDateTime targetDateTime) {
        if (forecasts.isEmpty()) {
            return null;
        }
        return forecasts.stream()
                .filter(forecast -> !forecast.getDateTime().isBefore(targetDateTime))
                .findFirst()
                .orElse(forecasts.get(forecasts.size() - 1));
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

    private String createAdjustedRecommendComment(ForecastEntity forecast, AltitudeAdjustment altitudeAdjustment) {
        if (forecast == null) {
            return "정상 기준 예보 데이터가 없습니다.";
        }
        if (!altitudeAdjustment.hasValue()) {
            return createRecommendComment(List.of(forecast));
        }
        if (altitudeAdjustment.temperature() <= 0.0 || altitudeAdjustment.windSpeed() >= 8.0) {
            return "고도 보정 기준 정상 체감 조건이 좋지 않습니다. 보온과 방풍 장비를 준비하세요.";
        }
        return "고도 보정 기준 정상 날씨도 산행 가능한 범위입니다.";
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

    private double calculateApparentTemperature(double temperature, double windSpeed, double humidity) {
        double windChill = 13.12
                + 0.6215 * temperature
                - 11.37 * Math.pow(Math.max(windSpeed * 3.6, 0.1), 0.16)
                + 0.3965 * temperature * Math.pow(Math.max(windSpeed * 3.6, 0.1), 0.16);
        if (temperature <= 10.0 && windSpeed > 1.3) {
            return roundOneDecimal(windChill);
        }
        if (temperature >= 27.0 && humidity >= 40.0) {
            return roundOneDecimal(temperature + (humidity - 40.0) * 0.04);
        }
        return roundOneDecimal(temperature - Math.min(windSpeed * 0.2, 2.0));
    }

    private Optional<SunTimeEntity> findSunTime(MountainEntity mountain, LocalDate date) {
        if (mountain == null || mountain.getId() == null) {
            return Optional.empty();
        }
        return sunTimeJpaRepository.findFirstByMountainEntityIdAndDate(mountain.getId(), date);
    }

    private Optional<DailyTemperatureEntity> findDailyTemperature(GridEntity grid, LocalDate date) {
        if (grid == null || grid.getId() == null) {
            return Optional.empty();
        }
        return dailyTemperatureJpaRepository.findFirstByGridEntityIdAndDate(grid.getId(), date);
    }

    private AltitudeAdjustment createAltitudeAdjustment(ForecastEntity forecast, int targetAltitude) {
        if (forecast == null) {
            return AltitudeAdjustment.none();
        }
        return new AltitudeAdjustment(
                applyTemperatureLapseRate(forecast.getTemperature(), targetAltitude),
                applyDeaconWindProfile(forecast.getWindSpeed(), targetAltitude)
        );
    }

    private double applyTemperatureLapseRate(double baseTemperature, int targetAltitude) {
        return roundOneDecimal(baseTemperature - (STANDARD_TEMPERATURE_LAPSE_RATE * Math.max(targetAltitude, 0)));
    }

    private double applyDeaconWindProfile(double baseWindSpeed, int targetAltitude) {
        double targetHeight = Math.max(STANDARD_WIND_MEASUREMENT_HEIGHT, targetAltitude);
        return roundOneDecimal(baseWindSpeed * Math.pow(targetHeight / STANDARD_WIND_MEASUREMENT_HEIGHT, DEACON_EXPONENT));
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String getImageUrl(ImageEntity image) {
        if (image == null) {
            return null;
        }
        return image.getImageUrl();
    }

    private record AltitudeAdjustment(
            Double temperature,
            Double windSpeed
    ) {

        private static AltitudeAdjustment none() {
            return new AltitudeAdjustment(null, null);
        }

        private boolean hasValue() {
            return temperature != null && windSpeed != null;
        }
    }
}
