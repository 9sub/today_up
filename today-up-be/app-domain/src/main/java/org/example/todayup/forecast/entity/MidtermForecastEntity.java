package org.example.todayup.forecast.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 중기예보 한 줄. 지역, 발표 시각, 날짜, 오전·오후마다 하나씩이다. 수집 프로그램이 저장하고 API는 읽기만 한다.
@Table(name = "midterm_forecast", uniqueConstraints = @UniqueConstraint(
        name = "uk_midterm_forecast",
        columnNames = {"land_reg_id", "tm_fc", "forecast_date", "period"}
))
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class MidtermForecastEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "land_reg_id", nullable = false, length = 20)
    private String landRegionId;

    @Column(name = "temperature_reg_id", nullable = false, length = 20)
    private String temperatureRegionId;

    @Column(nullable = false, length = 100)
    private String regionName;

    // 발표 시각. 예: 202612311800
    @Column(name = "tm_fc", nullable = false, length = 12)
    private String issuedAt;

    @Column(nullable = false)
    private LocalDate forecastDate;

    // AM, PM, 하루를 나누지 않는 8일 뒤부터는 DAY
    @Column(nullable = false, length = 10)
    private String period;

    @Column(length = 100)
    private String forecastText;

    private Integer precipitationProbability;

    private Double minTemperature;

    private Double maxTemperature;
}
