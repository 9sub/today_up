package org.example.todayup.forecast.domain;

public enum Sky {
    SUNNY("맑음", "화창"),
    CLOUDY("구름 조금", "구름 많음"),
    OVERCAST("흐림", "흐림");

    private final String description;
    private final String displayDescription;

    Sky(String description, String displayDescription) {
        this.description = description;
        this.displayDescription = displayDescription;
    }

    public String description() {
        return description;
    }

    public String displayDescription() {
        return displayDescription;
    }
}
