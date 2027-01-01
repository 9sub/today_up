package org.example.todayup.warning.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.example.todayup.forecast.service.ForecastService;
import org.example.todayup.forecast.service.HikingSchedule;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.example.todayup.warning.entity.CurrentWarningEntity;
import org.example.todayup.warning.entity.WarningCollectionEntity;
import org.example.todayup.warning.presentation.response.CourseWarningsResponse;
import org.example.todayup.warning.presentation.response.CurrentWarningsResponse;
import org.example.todayup.warning.presentation.response.CurrentWarningsResponse.MountainLocationResponse;
import org.example.todayup.warning.presentation.response.CurrentWarningsResponse.MountainWarningsResponse;
import org.example.todayup.warning.presentation.response.WarningResponse;
import org.example.todayup.warning.repository.CourseWarningRegionJpaRepository;
import org.example.todayup.warning.repository.CourseWarningRegionJpaRepository.MountainRegion;
import org.example.todayup.warning.repository.CurrentWarningJpaRepository;
import org.example.todayup.warning.repository.WarningCollectionJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WarningService {

    // 5분마다 받는다. 이 시간 동안 한 번도 받지 못하면 저장된 특보를 믿지 않는다.
    private static final Duration MAX_AGE = Duration.ofMinutes(15);

    // 심한 것부터, 같으면 먼저 발효되는 것부터.
    private static final Comparator<CurrentWarningEntity> MOST_SEVERE_FIRST =
            Comparator.comparing(CurrentWarningEntity::getLevel, Comparator.reverseOrder())
                    .thenComparing(CurrentWarningEntity::getEffectiveFrom)
                    .thenComparing(CurrentWarningEntity::getType)
                    .thenComparing(CurrentWarningEntity::getRegionName);

    private final CurrentWarningJpaRepository currentWarningJpaRepository;
    private final CourseWarningRegionJpaRepository courseWarningRegionJpaRepository;
    private final WarningCollectionJpaRepository warningCollectionJpaRepository;
    private final MountainJpaRepository mountainJpaRepository;
    private final ForecastService forecastService;

    @Transactional(readOnly = true)
    public CurrentWarningsResponse getCurrentWarnings() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime checkedAt = findCheckedAt();
        if (!isAvailable(checkedAt, now)) {
            return new CurrentWarningsResponse(checkedAt, false, List.of(), List.of(), List.of());
        }

        List<CurrentWarningEntity> warnings = currentWarningJpaRepository.findAll();
        Map<Long, String> mountainNames = new LinkedHashMap<>();
        Map<Long, Set<String>> mountainRegions = new LinkedHashMap<>();
        for (MountainRegion region : courseWarningRegionJpaRepository.findMountainRegions()) {
            mountainNames.put(region.getMountainId(), region.getMountainName());
            mountainRegions.computeIfAbsent(region.getMountainId(), id -> new HashSet<>()).add(region.getRegionId());
        }

        List<MountainWarningsResponse> mountains = mountainRegions.entrySet().stream()
                .map(entry -> new MountainWarningsResponse(
                        entry.getKey(),
                        mountainNames.get(entry.getKey()),
                        select(warnings, warning -> entry.getValue().contains(warning.getRegionId()), now)
                ))
                .filter(mountain -> !mountain.warnings().isEmpty())
                // 산 이름 순으로 온 목록이라, 같은 수준이면 이름 순이 유지된다.
                .sorted(Comparator.comparing(mountain -> mountain.warnings().getFirst().level(), Comparator.reverseOrder()))
                .toList();
        Set<String> linkedRegions = mountainRegions.values().stream().flatMap(Set::stream).collect(Collectors.toSet());

        return new CurrentWarningsResponse(
                checkedAt,
                true,
                mountains,
                select(warnings, warning -> !linkedRegions.contains(warning.getRegionId()), now),
                findMountainLocations()
        );
    }

    @Transactional(readOnly = true)
    public CourseWarningsResponse getCourseWarnings(Long courseId, LocalDateTime startDateTime) {
        HikingSchedule schedule = forecastService.getHikingSchedule(courseId, startDateTime);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime checkedAt = findCheckedAt();
        if (!isAvailable(checkedAt, now)) {
            return new CourseWarningsResponse(checkedAt, false, List.of(), List.of());
        }

        List<CurrentWarningEntity> warnings = currentWarningJpaRepository.findAllByCourseId(courseId);
        return new CourseWarningsResponse(
                checkedAt,
                true,
                select(warnings, warning -> overlaps(warning, schedule), now),
                select(warnings, warning -> releasedBy(warning, schedule.startAt())
                        && !warning.getEffectiveFrom().isAfter(now), now)
        );
    }

    private List<MountainLocationResponse> findMountainLocations() {
        return mountainJpaRepository.findAll().stream()
                .filter(mountain -> mountain.getLatitude() != null && mountain.getLongitude() != null)
                .map(mountain -> new MountainLocationResponse(
                        mountain.getId(), mountain.getName(), mountain.getLatitude(), mountain.getLongitude()))
                .toList();
    }

    // 예비특보는 시간대가 시작되는 때부터, 해제 예고는 시간대가 끝나는 때까지로 넉넉하게 잡는다.
    private static boolean overlaps(CurrentWarningEntity warning, HikingSchedule schedule) {
        return warning.getEffectiveFrom().isBefore(schedule.descentAt())
                && !releasedBy(warning, schedule.startAt());
    }

    private static boolean releasedBy(CurrentWarningEntity warning, LocalDateTime time) {
        return warning.getReleaseUntil() != null && !warning.getReleaseUntil().isAfter(time);
    }

    private static List<WarningResponse> select(
            List<CurrentWarningEntity> warnings,
            Predicate<CurrentWarningEntity> condition,
            LocalDateTime now
    ) {
        return warnings.stream()
                .filter(condition)
                .sorted(MOST_SEVERE_FIRST)
                .map(warning -> WarningResponse.of(warning, now))
                .toList();
    }

    private LocalDateTime findCheckedAt() {
        return warningCollectionJpaRepository.findById(WarningCollectionEntity.ID)
                .map(WarningCollectionEntity::getLastSuccessAt)
                .orElse(null);
    }

    private static boolean isAvailable(LocalDateTime checkedAt, LocalDateTime now) {
        return checkedAt != null && !checkedAt.isBefore(now.minus(MAX_AGE));
    }
}
