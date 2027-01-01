import type { CourseForecast, MidtermForecast } from '../composables/useCourseForecast';
import type { HikingCandidate, HikingPlan } from '../types/hikingTypes';
import { convertToIconName } from './utils';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

// 들어온 순서대로 정해지는 이름 색. 아홉 번째부터는 처음 색을 다시 쓴다.
const AVATAR_COLORS = [
  '#4facfe, #2456d6',
  '#c77dff, #7028c9',
  '#3ddc97, #0b7a5c',
  '#ffab5e, #d9480f',
  '#ff8ac4, #c2256f',
  '#4fd8e0, #0b7285',
  '#a3b1ff, #4c4fc4',
  '#c5d86d, #5c7a12',
];

export function avatarBackground(joinOrder: number) {
  return `linear-gradient(135deg, ${AVATAR_COLORS[(joinOrder - 1) % AVATAR_COLORS.length]})`;
}

// 예: 1.9 (토)
export function dayLabel(startAt: string) {
  const date = new Date(startAt);
  return `${date.getMonth() + 1}.${date.getDate()} (${WEEKDAYS[date.getDay()]})`;
}

// 예: 09:00
export function timeLabel(startAt: string) {
  const date = new Date(startAt);
  return `${twoDigits(date.getHours())}:${twoDigits(date.getMinutes())}`;
}

// 예: 1월 9일 토요일
export function longDayLabel(startAt: string) {
  const date = new Date(startAt);
  return `${date.getMonth() + 1}월 ${date.getDate()}일 ${WEEKDAYS[date.getDay()]}요일`;
}

export function weekdayLabel(date: Date) {
  return WEEKDAYS[date.getDay()];
}

// 서버가 받는 형식(시간대 없는 현지 시각). 예: 2027-01-09T09:00:00
export function toStartAt(date: Date, hour: number) {
  return `${date.getFullYear()}-${twoDigits(date.getMonth() + 1)}-${twoDigits(date.getDate())}T${twoDigits(hour)}:00:00`;
}

function twoDigits(value: number) {
  return String(value).padStart(2, '0');
}

// 속리산으로, 변산반도로, 한글로 끝나지 않으면 (으)로
export function withDirection(word: string) {
  const code = word.charCodeAt(word.length - 1) - 0xac00;
  if (code < 0 || code > 11171) return `${word}(으)로`;
  const finalConsonant = code % 28;
  return `${word}${finalConsonant === 0 || finalConsonant === 8 ? '로' : '으로'}`;
}

export function confirmedCandidateOf(plan: HikingPlan): HikingCandidate | null {
  return plan.candidates.find(({ id }) => id === plan.confirmedCandidateId) ?? null;
}

export function isPastPlan(plan: HikingPlan) {
  return confirmedCandidateOf(plan)?.past ?? plan.candidates.every(({ past }) => past);
}

// 한 후보라도 고른 사람 수. 이름만 적고 고르지 않은 사람은 빼고 센다.
export function voterCount(plan: HikingPlan) {
  return new Set(plan.candidates.flatMap(({ participantIds }) => participantIds)).size;
}

export function mountainNames(plan: HikingPlan) {
  return [...new Set(plan.candidates.map(({ mountainName }) => mountainName))].join(', ');
}

export const skyLabels: Record<string, string> = { SUNNY: '맑음', CLOUDY: '구름 많음', OVERCAST: '흐림' };
const SKY_FROM_WORST = ['OVERCAST', 'CLOUDY', 'SUNNY'];
const precipitationLabels: Record<string, string> = {
  RAIN: '비',
  SLEET: '비/눈',
  SNOW: '눈',
  SHOWER: '소나기',
  DRIZZLE: '빗방울',
  DRIZZLE_SNOW: '진눈깨비',
  SNOW_FLURRY: '눈날림',
};
// 서버가 산행 활동을 "나쁨"으로 매기는 기준과 같은 값이다.
const STRONG_WIND = 8;
const SEVERE_COLD = -5;

export function hasForecast(forecast: CourseForecast) {
  return !!(forecast.startCard || forecast.arrivalCard || forecast.descentCard);
}

/** 기상청 지역 이름은 "대전·세종·충남"처럼 온다. 예: 대전, 세종, 충남 지역 예보 */
export function midtermRegionLabel({ regionName }: MidtermForecast) {
  return `${regionName.replaceAll('·', ', ')} 지역 예보`;
}

/** 시도 단위 예보 한 줄. 예: 맑음, 강수확률 10% */
export function midtermSummary({ weather, sky, precipitationType, precipitationProbability }: MidtermForecast) {
  return {
    iconName: convertToIconName({ precipitationType, sky }),
    label: precipitationProbability === null ? weather : `${weather}, 강수확률 ${precipitationProbability}%`,
  };
}

/** 예보가 없을 때 적는 말. 10일 안쪽인데 없으면 아직 받지 못한 것이다. */
export function noForecastLabel(startAt: string) {
  const startDay = new Date(startAt).setHours(0, 0, 0, 0);
  const daysLeft = Math.round((startDay - new Date().setHours(0, 0, 0, 0)) / 86_400_000);
  return daysLeft >= 10 ? '10일 전부터 날씨가 보여요' : '아직 예보가 없어요';
}

/** 후보 카드에 적는 날씨 한 줄. 산행 중 가장 나쁜 날씨를 앞에 적고, 조심할 것은 따로 돌려준다. 예보가 없으면 null이다. */
export function weatherSummary(forecast: CourseForecast) {
  const { startCard, arrivalCard, descentCard, hourlyForecasts } = forecast;
  const cards = [startCard, arrivalCard, descentCard].filter((card) => card !== null);
  if (!cards.length) return null;

  // 시작, 정상, 하산 사이에만 비가 오는 날도 있어 시간별 예보까지 본다.
  const precipitationType =
    [...cards, ...hourlyForecasts].find((item) => item.precipitationType !== 'NONE')?.precipitationType ?? 'NONE';
  const sky = SKY_FROM_WORST.find((value) => cards.some((card) => card.sky === value)) ?? 'SUNNY';

  const cautions: string[] = [];
  if (arrivalCard && arrivalCard.windSpeed >= STRONG_WIND) cautions.push('정상 바람 강함');
  else if (cards.some((card) => card.windSpeed >= STRONG_WIND)) cautions.push('바람 강함');
  const lowest = Math.min(...cards.map((card) => card.temperature));
  if (lowest <= SEVERE_COLD) cautions.push(`최저 ${lowest}°`);

  const isGood = precipitationType === 'NONE' && cards.every((card) => card.hikingActivity === '좋음');
  const label = precipitationType === 'NONE' ? skyLabels[sky] : precipitationLabels[precipitationType] ?? '비 또는 눈';
  return {
    iconName: convertToIconName({ precipitationType, sky }),
    label: isGood ? (sky === 'SUNNY' ? '맑고 산행하기 좋음' : `${label}, 산행하기 좋음`) : label,
    cautions,
  };
}
