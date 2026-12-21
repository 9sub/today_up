package org.example.todayup.worker.kma.warning.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 특보구역 한 줄. 시각은 년월일시분 12자리다. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WarningRegionItem(
        @JsonProperty("REG_ID") String regionId,
        @JsonProperty("REG_UP") String parentId,
        @JsonProperty("TM_ST") String validFrom,
        @JsonProperty("TM_ED") String validTo
) {
}
