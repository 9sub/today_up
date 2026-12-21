package org.example.todayup.warning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 특보현황을 마지막으로 제대로 받은 시각. 한 줄만 있다. "특보 없음"과 "확인 못 함"을 구분하는 데 쓴다. */
@Entity
@Table(name = "warning_collection")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Getter
public class WarningCollectionEntity {

    public static final int ID = 1;

    @Id
    private Integer id;

    @Column(name = "last_success_at")
    private LocalDateTime lastSuccessAt;
}
