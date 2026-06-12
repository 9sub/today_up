import { theme } from '../theme/theme';
import type { MountainCourse, MountainData } from '../types/mountainTypes';

export interface Option {
  id: number;
  name: string;
}

type Background = 'sunny' | 'cloudy' | 'snow' | 'rain';

export function convertToIconName({
  precipitationType,
  sky,
}: {
  precipitationType: string;
  sky: string;
}) {
  if (precipitationType === 'NONE') {
    if (sky === 'SUNNY') return 'clear-day';
    if (sky === 'CLOUDY') return 'partly-cloudy-day';
    if (sky === 'OVERCAST') return 'cloudy';
  }
  if (precipitationType === 'RAIN' || precipitationType === 'SLEET') return 'rain';
  if (precipitationType === 'SNOW') return 'snow';
  if (precipitationType === 'SHOWER') return 'shower-rain';
  if (precipitationType === 'DRIZZLE' || precipitationType === 'DRIZZLE_SNOW') return 'occasional-rain';
  if (precipitationType === 'SNOW_FLURRY') return 'occasional-snow';
  return '';
}

export function parseDuration(totalDuration: number): { hour: number; min: number } {
  const hour = Math.floor(totalDuration);
  const min = Math.round((totalDuration - hour) * 60);
  return { hour, min };
}

export const covertToWeatherByIconName = (iconName: string): Background => {
  switch (iconName) {
    case 'clear-day':
      return 'sunny';
    case 'partly-cloudy-day':
    case 'cloudy':
      return 'cloudy';
    case 'snow':
    case 'occasional-snow':
      return 'snow';
    case 'shower-rain':
    case 'occasional-rain':
      return 'rain';
    default:
      return 'sunny';
  }
};

export const validateAccessToken = () => {
  const accessToken = localStorage.getItem('accessToken') ?? sessionStorage.getItem('accessToken');
  if (!accessToken) return false;

  try {
    const payload = JSON.parse(atob(accessToken.split('.')[1] ?? ''));
    const currentTime = Math.floor(Date.now() / 1000);
    if (payload.exp < currentTime) {
      localStorage.removeItem('accessToken');
      sessionStorage.removeItem('accessToken');
      return false;
    }
    return true;
  } catch {
    return false;
  }
};

export function refactorMountainDataToOptions(mountainsData: MountainData[]): Option[] {
  return mountainsData.map((mountain) => ({
    id: mountain.mountainId,
    name: mountain.mountainName,
  }));
}

export function refactorCoursesDataToOptions(coursesData: MountainCourse[]): Option[] {
  return coursesData.map((course) => ({
    id: course.courseId,
    name: course.courseName,
  }));
}

export function formatTimeDifference(pastISO: string): string {
  const diffMs = Date.now() - new Date(pastISO).getTime();
  if (diffMs < 0) return '';
  const diffMin = Math.floor(diffMs / 60000);
  const diffHour = Math.floor(diffMin / 60);
  const diffDay = Math.floor(diffHour / 24);
  if (diffMin < 60) return `${diffMin}분 전`;
  if (diffHour < 24) return `${diffHour}시간 전`;
  return `${diffDay}일 전`;
}

export function getThemeColor(value: keyof typeof theme.colors.grey = 100) {
  return theme.colors.grey[value];
}
