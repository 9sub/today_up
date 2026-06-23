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
                ? "11B00000:11B10101:수도권"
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
