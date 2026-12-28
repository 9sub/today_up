package org.example.todayup.forecast.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.example.todayup.forecast.domain.ForecastType;
import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.example.todayup.grid.entity.GridEntity;

// 같은 예보가 두 번 저장되는 것을 막고, 예보를 구역, 종류, 시각으로 찾는 인덱스로도 쓴다. 열 순서의 이유는 docs/adr/0012에 있다.
@Table(name = "forecast", uniqueConstraints = @UniqueConstraint(
        name = "uk_forecast_grid_type_time",
        columnNames = {"grid_id", "type", "date_time"}
))
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class ForecastEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double temperature;

    @Column(nullable = false)
    private String precipitation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Sky sky;

    private double humidity;

    @Enumerated(EnumType.STRING)
    @Column(name = "precipitation_type", nullable = false)
    private PrecipitationType precipitationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "wind_dir", nullable = false)
    private WindDirection windDir;

    @Column(name = "wind_speed")
    private double windSpeed;

    @Column(name = "date_time", nullable = false)
    private LocalDateTime dateTime;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ForecastType type;

    @Column(name = "precipitation_probability")
    private Double precipitationProbability;

    @Column(name = "snow_accumulation", nullable = false)
    private String snowAccumulation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grid_id")
    private GridEntity gridEntity;
}
