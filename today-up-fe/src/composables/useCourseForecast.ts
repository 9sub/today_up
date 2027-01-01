import { computed, type Ref } from 'vue';
import useApiQuery from './useApiQuery';

export interface ForecastCardData {
  dateTime: string;
  hikingActivity: string;
  temperature: number;
  apparentTemperature: number;
  temperatureDescription: string;
  precipitation: string;
  precipitationProbability?: number | null;
  probabilityDescription: string;
  precipitationType: string;
  precipitationTypeDescription?: string;
  sky: string;
  skyDescription: string;
  windSpeed: number;
  windSpeedDescription: string;
  humidity: number;
  humidityDescription: string;
  highestTemperature: number | null;
  lowestTemperature: number | null;
  windDirection?: string;
  sunrise?: string | null;
  sunset?: string | null;
  title?: string;
}

export interface MidtermForecast {
  regionName: string;
  weather: string;
  sky: string;
  precipitationType: string;
  precipitationProbability: number | null;
}

export interface CourseForecast {
  startCard: ForecastCardData | null;
  arrivalCard: ForecastCardData | null;
  descentCard: ForecastCardData | null;
  courseAltitude: number;
  recommendComment: string;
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
    precipitationProbability: number | null;
    precipitationType: string;
    sky: string;
    humidity: number;
    windSpeed: number;
  }>;
  // 산 단위 예보가 아직 없는 날짜에만 온다.
  midtermForecast?: MidtermForecast | null;
}

export default function useCourseForecast(
  courseId: Ref<number>,
  startDateTime: Ref<string>,
) {
  return useApiQuery<CourseForecast>(
    computed(() => `/card/course/${courseId.value}/forecast`),
    computed(() => ({
      startDateTime: startDateTime.value,
    })),
    {
      retry: 3,
      enabled: computed(() => !!courseId.value),
      placeholderData: (prev: CourseForecast | undefined) => prev,
    },
  );
}
