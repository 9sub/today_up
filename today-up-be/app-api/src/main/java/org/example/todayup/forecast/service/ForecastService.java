package org.example.todayup.forecast.service;

import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.entity.ForecastEntity;
import org.example.todayup.forecast.presentation.response.CourseForecastResponse;
import org.example.todayup.forecast.presentation.response.ForecastCardResponse;
import org.example.todayup.forecast.presentation.response.ForecastResponse;
import org.example.todayup.forecast.repository.ForecastJpaRepository;
import org.example.todayup.grid.entity.GridEntity;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.CoursePointEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.exception.MountainExceptionCode;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.CoursePointJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ForecastService {

    private final ForecastJpaRepository forecastJpaRepository;
    private final MountainJpaRepository mountainJpaRepository;
    private final CourseJpaRepository courseJpaRepository;
    private final CoursePointJpaRepository coursePointJpaRepository;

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
    public CourseForecastResponse getCourseForecast(Long courseId) {
        CourseEntity course = courseJpaRepository.findById(courseId)
                .orElseThrow(() -> new TodayUpException(MountainExceptionCode.COURSE_NOT_FOUND));
        List<Integer> gridIds = coursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc(courseId)
                .stream()
                .map(CoursePointEntity::getGridEntity)
                .filter(grid -> grid != null)
                .map(GridEntity::getId)
                .distinct()
                .toList();

        List<ForecastEntity> forecasts = gridIds.isEmpty()
                ? List.of()
                : forecastJpaRepository.findAllByGridEntityIdInAndTypeOrderByDateTimeAsc(gridIds, ForecastType.SHORT);
        List<ForecastEntity> orderedForecasts = forecasts.stream()
                .sorted(Comparator.comparing(ForecastEntity::getDateTime))
                .toList();

        return new CourseForecastResponse(
                toForecastCard("출발", getOrNull(orderedForecasts, 0)),
                toForecastCard("도착", getOrNull(orderedForecasts, 1)),
                toForecastCard("보정 도착", getOrNull(orderedForecasts, 1)),
                toForecastCard("하산", getOrNull(orderedForecasts, 2)),
                course.getAltitude(),
                createRecommendComment(orderedForecasts),
                createRecommendComment(orderedForecasts)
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

    private ForecastCardResponse toForecastCard(String title, ForecastEntity forecast) {
        if (forecast == null) {
            return null;
        }

        double apparentTemperature = forecast.getTemperature() - 1.0;
        return new ForecastCardResponse(
                title,
                forecast.getDateTime(),
                createHikingActivity(forecast),
                forecast.getTemperature(),
                apparentTemperature,
                "현재 저장된 예보 기준 기온입니다.",
                forecast.getPrecipitation(),
                createProbabilityDescription(forecast),
                forecast.getPrecipitationType(),
                forecast.getSky(),
                forecast.getSky().description(),
                forecast.getWindSpeed(),
                createWindSpeedDescription(forecast.getWindSpeed()),
                forecast.getHumidity(),
                createHumidityDescription(forecast.getHumidity()),
                forecast.getTemperature(),
                forecast.getTemperature()
        );
    }

    private ForecastEntity getOrNull(List<ForecastEntity> forecasts, int index) {
        if (index >= forecasts.size()) {
            return null;
        }
        return forecasts.get(index);
    }

    private String createRecommendComment(List<ForecastEntity> forecasts) {
        if (forecasts.isEmpty()) {
            return "저장된 예보 데이터가 없습니다.";
        }
        return "저장된 단기 예보 기준 산행 정보를 확인하세요.";
    }

    private String createHikingActivity(ForecastEntity forecast) {
        if (forecast.getPrecipitationType().code() > 0 || forecast.getWindSpeed() >= 8.0) {
            return "나쁨";
        }
        if (forecast.getWindSpeed() >= 4.0 || forecast.getHumidity() >= 85.0) {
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
}
