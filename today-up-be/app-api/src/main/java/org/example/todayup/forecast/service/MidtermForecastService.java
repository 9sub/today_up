package org.example.todayup.forecast.service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.entity.MidtermForecastEntity;
import org.example.todayup.forecast.presentation.response.MidtermForecastResponse;
import org.example.todayup.forecast.repository.MidtermForecastJpaRepository;
import org.example.todayup.mountain.entity.CourseEntity;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MidtermForecastService {

    private static final Comparator<MidtermForecastResponse> BY_BADNESS = Comparator
            .comparing((MidtermForecastResponse forecast) -> !PrecipitationType.NONE.name().equals(forecast.precipitationType()))
            .thenComparing(forecast -> Sky.valueOf(forecast.sky()))
            .thenComparing(
                    MidtermForecastResponse::precipitationProbability,
                    Comparator.nullsFirst(Comparator.naturalOrder())
            );

    private final MidtermForecastJpaRepository midtermForecastJpaRepository;

    /** 가장 최근 발표에서 산행 시간에 걸리는 예보를 찾는다. 오전과 오후에 모두 걸리면 더 나쁜 쪽이다. 없으면 null이다. */
    public MidtermForecastResponse find(CourseEntity course, LocalDateTime startAt, LocalDateTime descentAt) {
        if (course.getMidtermRegionId() == null) {
            return null;
        }
        List<MidtermForecastEntity> forecasts = midtermForecastJpaRepository
                .findAllByLandRegionIdAndForecastDateOrderByIssuedAtDesc(course.getMidtermRegionId(), startAt.toLocalDate());

        return forecasts.stream()
                .filter(forecast -> forecast.getIssuedAt().equals(forecasts.getFirst().getIssuedAt()))
                .filter(forecast -> isDuringHike(forecast.getPeriod(), startAt, descentAt))
                .map(this::toResponse)
                .max(BY_BADNESS)
                .orElse(null);
    }

    private boolean isDuringHike(String period, LocalDateTime startAt, LocalDateTime descentAt) {
        LocalDateTime noon = startAt.toLocalDate().atTime(LocalTime.NOON);
        return switch (period) {
            case "AM" -> startAt.isBefore(noon);
            case "PM" -> descentAt.isAfter(noon);
            default -> true;
        };
    }

    // 기상청 문구는 "맑음", "구름많음", "흐림"이거나 "구름많고 비", "흐리고 비/눈"처럼 하늘과 강수를 이은 것이다.
    private MidtermForecastResponse toResponse(MidtermForecastEntity forecast) {
        String text = forecast.getForecastText();
        Sky sky = text.startsWith("흐") ? Sky.OVERCAST : text.startsWith("구름") ? Sky.CLOUDY : Sky.SUNNY;
        return new MidtermForecastResponse(
                forecast.getRegionName(),
                text.replace("구름많", "구름 많"),
                sky.name(),
                precipitationTypeOf(text).name(),
                forecast.getPrecipitationProbability()
        );
    }

    private PrecipitationType precipitationTypeOf(String text) {
        if (text.contains("소나기")) {
            return PrecipitationType.SHOWER;
        }
        if (text.contains("비/눈") || text.contains("눈/비")) {
            return PrecipitationType.SLEET;
        }
        if (text.contains("눈")) {
            return PrecipitationType.SNOW;
        }
        return text.contains("비") ? PrecipitationType.RAIN : PrecipitationType.NONE;
    }
}
