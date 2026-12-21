package org.example.todayup.warning.domain;

import java.util.Arrays;
import java.util.Optional;

/** 특보 수준. 뒤에 있을수록 심하다. */
public enum WarningLevel {

    PRELIMINARY("예비", " 예비특보"),
    ADVISORY("주의", "주의보"),
    WARNING("경보", "경보"),
    SEVERE_WARNING("중대경보", "중대경보");

    private final String kmaName;
    private final String titleSuffix;

    WarningLevel(String kmaName, String titleSuffix) {
        this.kmaName = kmaName;
        this.titleSuffix = titleSuffix;
    }

    public static Optional<WarningLevel> fromKmaName(String kmaName) {
        return Arrays.stream(values())
                .filter(level -> level.kmaName.equals(kmaName))
                .findFirst();
    }

    /** 강풍 → 강풍주의보, 대설 → 대설 예비특보. */
    public String titleOf(String type) {
        return type + titleSuffix;
    }
}
