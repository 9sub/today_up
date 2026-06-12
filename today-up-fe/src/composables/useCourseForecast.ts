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
}

export default function useCourseForecast(courseId: Ref<number>, startDateTime: Ref<string>) {
  return useApiQuery<CourseForecast>(
    computed(() => `/card/course/${courseId.value}/forecast`),
    computed(() => ({ startDateTime: startDateTime.value })),
    {
      retry: 3,
      enabled: computed(() => !!courseId.value),
      placeholderData: (prev: CourseForecast | undefined) => prev,
    },
  );
}
