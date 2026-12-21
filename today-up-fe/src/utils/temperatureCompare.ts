const COLDER_BAR_HEIGHT = 20;
const FULL_GAP = 10;

// 낮은 쪽 막대는 늘 같은 높이로 두고, 높은 쪽을 온도 차이만큼 키운다.
// 고정된 온도 범위로 높이를 정하면 -1°와 -8°처럼 몇 도 차이가 거의 안 보인다.
// 차이가 10° 이상이면 높은 쪽이 꽉 찬다.
export function temperatureBarHeight(temperature: number, other: number) {
  const gap = temperature - other;
  if (gap <= 0) return COLDER_BAR_HEIGHT;
  return COLDER_BAR_HEIGHT + (100 - COLDER_BAR_HEIGHT) * Math.min(1, gap / FULL_GAP);
}

export function summitTemperatureGapLabel(surface: number, summit: number) {
  const gap = Math.round((summit - surface) * 10) / 10;
  if (gap === 0) return '정상과 산 아래가 같아요';
  return `정상이 ${Math.abs(gap)}° 더 ${gap < 0 ? '낮아요' : '높아요'}`;
}
