package org.example.todayup.worker.kma.warning.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 특보현황 한 줄. 값 뒤에 빈칸이 붙어 온다. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WarningItem(
        @JsonProperty("REG_ID") String regionId,
        @JsonProperty("REG_KO") String regionName,
        @JsonProperty("TM_FC") String announcedAt,
        @JsonProperty("TM_EF") String effectiveAt,
        @JsonProperty("WRN") String type,
        @JsonProperty("LVL") String level,
        @JsonProperty("ED_TM") String releaseNotice
) {
}
