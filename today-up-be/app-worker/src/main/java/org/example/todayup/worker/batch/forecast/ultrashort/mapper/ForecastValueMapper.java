package org.example.todayup.worker.batch.forecast.ultrashort.mapper;

import org.example.todayup.forecast.domain.PrecipitationType;
import org.example.todayup.forecast.domain.Sky;
import org.example.todayup.forecast.domain.WindDirection;
import org.springframework.stereotype.Component;

@Component
public class ForecastValueMapper {

    public Sky mapSky(String code) {
        return switch (normalize(code)) {
            case "1" -> Sky.SUNNY;
            case "3" -> Sky.CLOUDY;
            case "4" -> Sky.OVERCAST;
            default -> Sky.OVERCAST;
        };
    }

    public PrecipitationType mapPrecipitationType(String code) {
        return switch (normalize(code)) {
            case "1" -> PrecipitationType.RAIN;
            case "2" -> PrecipitationType.SLEET;
            case "3" -> PrecipitationType.SNOW;
            case "4" -> PrecipitationType.SHOWER;
            case "5" -> PrecipitationType.DRIZZLE;
            case "6" -> PrecipitationType.DRIZZLE_SNOW;
            case "7" -> PrecipitationType.SNOW_FLURRY;
            default -> PrecipitationType.NONE;
        };
    }

    public PrecipitationType derivePrecipitationType(String precipitation, String snowAccumulation) {
        boolean hasRain = precipitation != null && !precipitation.isBlank() && !"강수없음".equals(precipitation.trim());
        boolean hasSnow = snowAccumulation != null && !snowAccumulation.isBlank() && !"적설없음".equals(snowAccumulation.trim());

        if (hasRain && hasSnow) {
            return PrecipitationType.SLEET;
        }
        if (hasSnow) {
            return PrecipitationType.SNOW;
        }
        if (hasRain) {
            return PrecipitationType.RAIN;
        }
        return PrecipitationType.NONE;
    }

    public WindDirection mapWindDirection(String rawDegree) {
        double degree = parseDouble(rawDegree, 0.0);

        if (degree >= 348.75 || degree < 11.25) return WindDirection.N;
        if (degree < 33.75) return WindDirection.NNE;
        if (degree < 56.25) return WindDirection.NE;
        if (degree < 78.75) return WindDirection.ENE;
        if (degree < 101.25) return WindDirection.E;
        if (degree < 123.75) return WindDirection.ESE;
        if (degree < 146.25) return WindDirection.SE;
        if (degree < 168.75) return WindDirection.SSE;
        if (degree < 191.25) return WindDirection.S;
        if (degree < 213.75) return WindDirection.SSW;
        if (degree < 236.25) return WindDirection.SW;
        if (degree < 258.75) return WindDirection.WSW;
        if (degree < 281.25) return WindDirection.W;
        if (degree < 303.75) return WindDirection.WNW;
        if (degree < 326.25) return WindDirection.NW;
        if (degree < 348.75) return WindDirection.NNW;
        return WindDirection.N;
    }

    public double parseDouble(String value, double defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }

        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    public Double parseDoubleOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return Double.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.trim();
    }
}
