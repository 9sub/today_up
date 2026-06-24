import { computed, type Ref } from 'vue';
import useApiQuery from './useApiQuery';

export interface ForecastCardData {
  dateTime: string;
  hikingActivity: string;
  temperature: number;
  apparentTemperature: number;
  temperatureDescription: string;
  precipitation: string;
  probabilityDescription: string;
  precipitationType: string;
  sky: string;
  skyDescription: string;
  windSpeed: number;
  windSpeedDescription: string;
  humidity: number;
  humidityDescription: string;
  highestTemperature: number;
  lowestTemperature: number;
  windDirection?: string;
  sunrise?: string | null;
  sunset?: string | null;
  theoreticalTemperature?: number | null;
  theoreticalWindSpeed?: number | null;
  title?: string;
}

export interface CourseForecast {
  startCard: ForecastCardData;
  arrivalCard: ForecastCardData;
  adjustedArrivalCard: ForecastCardData;
  descentCard: ForecastCardData;
  courseAltitude: number;
  recommendComment: string;
  adjustedRecommendComment: string;
  mountainId: number;
  mountainName: string;
  courseId: number;
  courseName: string;
  courseImageUrl: string | null;
  mountainImageUrl: string | null;
  startDateTime: string;
  arrivalDateTime: string;
  descentDateTime: string;
  sunrise: string | null;
  sunset: string | null;
  altitudeCorrectionApplied: boolean;
  aiPackingRecommendation?: {
    summary: string;
    essentials: string[];
    optionalItems: string[];
    cautionItems: string[];
    source: string;
  } | null;
  hourlyForecasts: Array<{
    dateTime: string;
    temperature: number;
    precipitation: string;
    precipitationProbability: number;
    precipitationType: string;
    sky: string;
    humidity: number;
    windSpeed: number;
  }>;
}

export default function useCourseForecast(
  courseId: Ref<number>,
  startDateTime: Ref<string>,
  altitudeCorrection: Ref<boolean>,
) {
  return useApiQuery<CourseForecast>(
    computed(() => `/card/course/${courseId.value}/forecast`),
    computed(() => ({
      startDateTime: startDateTime.value,
      altitudeCorrection: altitudeCorrection.value,
    })),
    {
      retry: 3,
      enabled: computed(() => !!courseId.value),
      placeholderData: (prev: CourseForecast | undefined) => prev,
    },
  );
}
