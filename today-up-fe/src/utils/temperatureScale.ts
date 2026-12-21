const STEP = 5;
const MIN_SPAN = 10;
const EDGE_PADDING = 2;

export interface TemperatureScale {
  min: number;
  max: number;
}

// 비교할 온도들이 들어가는 눈금 범위. 값에 맞춰 좁혀야 차이가 위치로 드러난다.
// 5° 단위로 끊고 10°보다 좁히지 않아, 1~2° 차이가 큰 차이처럼 보이지 않게 한다.
export function createTemperatureScale(temperatures: number[]): TemperatureScale | null {
  if (temperatures.length === 0) return null;
  const min = Math.floor((Math.min(...temperatures) - EDGE_PADDING) / STEP) * STEP;
  const max = Math.ceil((Math.max(...temperatures) + EDGE_PADDING) / STEP) * STEP;
  return { min, max: Math.max(max, min + MIN_SPAN) };
}

export function temperaturePosition(temperature: number, scale: TemperatureScale) {
  return ((temperature - scale.min) / (scale.max - scale.min)) * 100;
}

export function summitTemperatureGapLabel(surface: number, summit: number) {
  const gap = Math.round((summit - surface) * 10) / 10;
  if (gap === 0) return '정상과 산 아래 기온이 같아요';
  return `정상이 ${Math.abs(gap)}° 더 ${gap < 0 ? '낮아요' : '높아요'}`;
}
