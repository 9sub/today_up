package org.example.todayup.warning.domain;

public enum WarningChangeType {
    /** 새로 나타남. */
    ISSUED,
    /** 수준·시각·해제 예고가 바뀜. */
    CHANGED,
    /** 예비특보가 주의보나 경보로 바뀌어 사라짐. */
    REPLACED,
    /** 해제됨. */
    RELEASED
}
