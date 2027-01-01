package org.example.todayup.worker.batch.forecast.midterm.reader;

import java.util.Arrays;
import java.util.List;
import org.example.todayup.worker.batch.forecast.midterm.dto.MidtermForecastTarget;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.stereotype.Component;

@Component
@StepScope
public class MidtermForecastReader implements ItemReader<MidtermForecastTarget> {

    // 중기육상예보는 전국을 10개 지역으로 나눠 나온다. 기온은 도시별로 나와 지역마다 도시 하나를 쓴다.
    private static final String ALL_REGIONS = String.join(",",
            "11B00000:11B10101:수도권",
            "11D10000:11D10301:강원영서",
            "11D20000:11D20501:강원영동",
            "11C20000:11C20401:대전·세종·충남",
            "11C10000:11C10301:충북",
            "11F20000:11F20501:전남·광주",
            "11F10000:11F10201:전북",
            "11H10000:11H10701:대구·경북",
            "11H20000:11H20201:부산·울산·경남",
            "11G00000:11G00201:제주"
    );

    private final List<MidtermForecastTarget> targets;
    private int index;

    public MidtermForecastReader(KmaApiProperties kmaApiProperties) {
        this.targets = parseTargets(kmaApiProperties.midtermTargets());
    }

    @Override
    public MidtermForecastTarget read() {
        if (index >= targets.size()) {
            return null;
        }
        return targets.get(index++);
    }

    private List<MidtermForecastTarget> parseTargets(String rawTargets) {
        String targetsText = rawTargets == null || rawTargets.isBlank()
                ? ALL_REGIONS
                : rawTargets;

        return Arrays.stream(targetsText.split(","))
                .map(String::trim)
                .filter(target -> !target.isBlank())
                .map(this::parseTarget)
                .toList();
    }

    private MidtermForecastTarget parseTarget(String rawTarget) {
        String[] parts = rawTarget.split(":", 3);
        if (parts.length < 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid KMA midterm target. Expected landRegId:temperatureRegId[:regionName], actual=" + rawTarget
            );
        }

        String regionName = parts.length == 3 && !parts[2].isBlank() ? parts[2].trim() : parts[0].trim();
        return new MidtermForecastTarget(parts[0].trim(), parts[1].trim(), regionName);
    }
}
