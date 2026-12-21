<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { css } from '@emotion/css';
import useCourseForecast from '../composables/useCourseForecast';
import useApiQuery from '../composables/useApiQuery';
import bgFixed from '../assets/Bg-fixed.png';
import { precipitationLabel, precipitationProbabilityLabel } from '../utils/precipitation';
import { createTemperatureScale, summitTemperatureGapLabel, temperaturePosition } from '../utils/temperatureScale';

interface CourseDetail {
  id: number;
  mountainId: number;
  mountainName: string;
  mountainImageUrl: string | null;
  name: string;
  altitude: number;
  imageUrl: string | null;
}

interface PackingRecommendation {
  summary: string;
  essentials: string[];
  optionalItems: string[];
  cautionItems: string[];
  source: 'AI' | 'PENDING' | 'AI_ERROR' | string;
}

const route = useRoute();
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';
const AI_WAIT_TIMEOUT_MS = 7000;
const AI_PROGRESS_INTERVAL_MS = 100;
const courseId = computed(() => Number(route.query.courseId ?? 0));
const NO_DATA = '정보 없음';
const initialStart = createInitialStartDate();
const selectedStartDate = ref(formatLocalDate(initialStart));
const selectedStartTime = ref(formatLocalTime(initialStart));
const startDateTime = computed(() => `${selectedStartDate.value}T${selectedStartTime.value}:00`);
const startDateOptions = computed(() => {
  const today = new Date();
  return [
    { id: 1, label: '오늘', date: formatLocalDate(today), caption: formatShortDate(today) },
    { id: 2, label: '내일', date: formatLocalDate(addDays(today, 1)), caption: formatShortDate(addDays(today, 1)) },
    { id: 3, label: '모레', date: formatLocalDate(addDays(today, 2)), caption: formatShortDate(addDays(today, 2)) },
  ];
});
const departureTimeOptions = Array.from({ length: 48 }, (_, index) => {
  const hour = Math.floor(index / 2);
  const minute = index % 2 === 0 ? 0 : 30;
  return `${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}`;
});

function createInitialStartDate() {
  const weekdayId = Math.min(Math.max(Number(route.query.weekdayId ?? 1), 1), 3);
  const start = new Date();
  start.setDate(start.getDate() + weekdayId - 1);
  return roundUpToNextHalfHour(start);
}

function addDays(date: Date, days: number) {
  const next = new Date(date);
  next.setDate(next.getDate() + days);
  return next;
}

function roundUpToNextHalfHour(date: Date) {
  const rounded = new Date(date);
  rounded.setSeconds(0, 0);
  const minutes = rounded.getMinutes();
  const nextMinutes = Math.ceil(minutes / 30) * 30;
  if (nextMinutes === 60) {
    rounded.setHours(rounded.getHours() + 1, 0, 0, 0);
  } else {
    rounded.setMinutes(nextMinutes, 0, 0);
  }
  return rounded;
}

const forecastQuery = useCourseForecast(courseId, startDateTime);
const courseDetailQuery = useApiQuery<CourseDetail>(
  computed(() => `/api/courses/${courseId.value}`),
  {},
  {
    retry: 1,
    enabled: computed(() => !!courseId.value),
    staleTime: 1000 * 60 * 10,
  },
);
const aiPackingRecommendation = ref<PackingRecommendation | null>(null);
const packingRecommendationError = ref<Error | null>(null);
const packingRecommendationProgress = ref(0);
let packingRecommendationEventSource: EventSource | null = null;
let packingRecommendationProgressTimer: number | null = null;

function closePackingRecommendationStream() {
  if (!packingRecommendationEventSource) return;
  packingRecommendationEventSource.close();
  packingRecommendationEventSource = null;
}

function clearPackingRecommendationTimers() {
  if (packingRecommendationProgressTimer !== null) {
    window.clearInterval(packingRecommendationProgressTimer);
    packingRecommendationProgressTimer = null;
  }
}

function stopPackingRecommendationWait() {
  clearPackingRecommendationTimers();
  closePackingRecommendationStream();
}

function createPackingRecommendationStreamUrl() {
  const params = new URLSearchParams({
    startDateTime: startDateTime.value,
  });
  return `${API_BASE_URL}/card/course/${courseId.value}/packing-recommendation/stream?${params.toString()}`;
}

function subscribePackingRecommendationStream() {
  stopPackingRecommendationWait();
  if (!courseId.value) return;

  packingRecommendationProgress.value = 0;
  aiPackingRecommendation.value = {
    summary: 'AI 준비물 추천을 생성 중입니다.',
    essentials: [],
    optionalItems: [],
    cautionItems: [],
    source: 'PENDING',
  };
  packingRecommendationError.value = null;

  const eventSource = new EventSource(createPackingRecommendationStreamUrl());
  packingRecommendationEventSource = eventSource;
  const startedAt = Date.now();

  packingRecommendationProgressTimer = window.setInterval(() => {
    const elapsed = Date.now() - startedAt;
    packingRecommendationProgress.value = Math.min(100, Math.round((elapsed / AI_WAIT_TIMEOUT_MS) * 100));
    if (packingRecommendationProgress.value >= 100 && packingRecommendationProgressTimer !== null) {
      window.clearInterval(packingRecommendationProgressTimer);
      packingRecommendationProgressTimer = null;
    }
  }, AI_PROGRESS_INTERVAL_MS);

  eventSource.addEventListener('recommendation', (event) => {
    const recommendation = JSON.parse((event as MessageEvent).data) as PackingRecommendation;
    aiPackingRecommendation.value = recommendation;
    if (recommendation.source === 'AI' || recommendation.source === 'AI_ERROR') {
      packingRecommendationProgress.value = 100;
      stopPackingRecommendationWait();
    }
  });

  eventSource.onerror = () => {
    if (aiPackingRecommendation.value?.source === 'AI' || aiPackingRecommendation.value?.source === 'AI_ERROR') {
      stopPackingRecommendationWait();
      return;
    }
    packingRecommendationError.value = new Error('AI 준비물 추천 스트림 연결에 실패했습니다.');
    stopPackingRecommendationWait();
  };
}

watch([courseId, startDateTime], subscribePackingRecommendationStream, { immediate: true });
onBeforeUnmount(stopPackingRecommendationWait);

const data = computed(() => forecastQuery.data.value);
const courseDetail = computed(() => courseDetailQuery.data.value);
const mountainName = computed(() => data.value?.mountainName ?? courseDetail.value?.mountainName ?? 'TODAY UP');
const courseName = computed(() => data.value?.courseName ?? courseDetail.value?.name ?? '산행 예보');
const courseAltitude = computed(() => data.value?.courseAltitude ?? courseDetail.value?.altitude ?? null);
const courseHeroImageUrl = computed(() => data.value?.courseImageUrl ?? courseDetail.value?.imageUrl ?? null);
const mountainHeroImageUrl = computed(() => data.value?.mountainImageUrl ?? courseDetail.value?.mountainImageUrl ?? null);
const displayCards = computed(() => [
  { key: 'start', title: '시작', marker: 'START', dateTime: data.value?.startDateTime, card: data.value?.startCard ?? null },
  { key: 'arrival', title: '정상', marker: 'TOP', dateTime: data.value?.arrivalDateTime, card: data.value?.arrivalCard ?? null },
  { key: 'descent', title: '하산', marker: 'DOWN', dateTime: data.value?.descentDateTime, card: data.value?.descentCard ?? null },
]);
const surfaceCard = computed(() => data.value?.startCard ?? null);
const summitCard = computed(() => data.value?.arrivalCard ?? null);
const temperaturePoints = computed(() => {
  const points = [
    { key: 'surface', name: '산 아래', temperature: surfaceCard.value?.temperature },
    { key: 'summit', name: '정상', temperature: summitCard.value?.temperature },
  ].filter((point): point is { key: string; name: string; temperature: number } => point.temperature != null);
  const scale = createTemperatureScale(points.map((point) => point.temperature));
  if (!scale) return null;
  return {
    scale,
    points: points.map((point) => ({ ...point, left: temperaturePosition(point.temperature, scale) })),
  };
});
const temperatureGap = computed(() => {
  if (!data.value) return '--';
  if (!surfaceCard.value || !summitCard.value) return NO_DATA;
  return summitTemperatureGapLabel(surfaceCard.value.temperature, summitCard.value.temperature);
});
const temperatureGapStyle = computed(() => {
  const lefts = temperaturePoints.value?.points.map((point) => point.left) ?? [];
  if (lefts.length < 2) return null;
  const left = Math.min(...lefts);
  return { left: `${left}%`, width: `${Math.max(...lefts) - left}%` };
});
const compareTimes = computed(() => data.value
  ? ` · 산 아래 ${formatHour(data.value.startDateTime)}, 정상 ${formatHour(data.value.arrivalDateTime)}`
  : '');
const surfaceWindWidth = computed(() => surfaceCard.value ? windWidth(surfaceCard.value.windSpeed) : 12);
const summitWindWidth = computed(() => summitCard.value ? windWidth(summitCard.value.windSpeed) : 12);
const recommendation = computed(() => {
  const aiRecommendation = aiPackingRecommendation.value;
  if (aiRecommendation?.source === 'AI' && aiRecommendation.summary) return aiRecommendation.summary;
  if (aiRecommendation?.source === 'PENDING') return 'AI가 코스별 산행 코멘트를 생성 중입니다.';
  if (aiRecommendation?.source === 'AI_ERROR') return aiRecommendation.summary;
  return 'AI 코스 코멘트를 불러오는 중입니다.';
});
const isAiPackingReady = computed(() => aiPackingRecommendation.value?.source === 'AI');
const isAiPackingPending = computed(() => aiPackingRecommendation.value?.source === 'PENDING');
const shouldShowPackingProgress = computed(() => isAiPackingPending.value);
const packingStatusMessage = computed(() => {
  if (packingRecommendationError.value) {
    return packingRecommendationError.value.message;
  }
  const recommendation = aiPackingRecommendation.value;
  if (!recommendation) return 'AI 준비물 추천을 불러오는 중입니다.';
  if (recommendation.source === 'PENDING') return recommendation.summary;
  if (recommendation.source === 'AI_ERROR') return recommendation.summary;
  if (recommendation.source !== 'AI') return `AI 준비물 추천 상태를 확인할 수 없습니다. source=${recommendation.source}`;
  return recommendation.summary;
});
const packingPreviewItems = computed(() => {
  const recommendation = aiPackingRecommendation.value;
  if (!recommendation || recommendation.source !== 'AI') return [];
  return [
    ...recommendation.essentials.slice(0, 5),
    ...recommendation.optionalItems.slice(0, 2),
  ];
});
const formattedStart = computed(() => formatDateTime(data.value?.startDateTime ?? startDateTime.value));
const sunrise = computed(() => formatSunTime(data.value?.sunrise));
const sunset = computed(() => formatSunTime(data.value?.sunset));
const temperatureRange = computed(() => {
  if (!data.value) return '--';
  const lowest = surfaceCard.value?.lowestTemperature ?? null;
  const highest = surfaceCard.value?.highestTemperature ?? null;
  if (lowest === null && highest === null) return NO_DATA;
  return `${lowest === null ? NO_DATA : `${lowest}°`} / ${highest === null ? NO_DATA : `${highest}°`}`;
});

function formatSunTime(value?: string | null) {
  if (!data.value) return '--:--';
  return value ? value.slice(0, 5) : NO_DATA;
}

function formatDateTime(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return `${date.getMonth() + 1}.${date.getDate()} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
}

function formatHour(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '--:--';
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
}

function formatLocalDate(date: Date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function formatShortDate(date: Date) {
  return `${date.getMonth() + 1}.${date.getDate()}`;
}

function formatLocalTime(date: Date) {
  const hour = String(date.getHours()).padStart(2, '0');
  const minute = String(date.getMinutes()).padStart(2, '0');
  return `${hour}:${minute}`;
}

function windWidth(windSpeed: number) {
  return Math.min(100, Math.max(12, Math.round((windSpeed / 12) * 100)));
}

function activityClass(activity: string) {
  if (activity.includes('나쁨')) return badBadgeClass;
  if (activity.includes('보통')) return averageBadgeClass;
  return goodBadgeClass;
}

const pageClass = css`
  position: relative;
  height: calc(100dvh - 5rem);
  overflow: hidden;
  color: var(--grey-100);

  @media (max-width: 900px) {
    height: auto;
    min-height: calc(100dvh - 5rem);
    overflow: visible;
  }
`;

const bgClass = css`
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: -2;
`;

const shadeClass = css`
  position: absolute;
  inset: 0;
  background:
    linear-gradient(180deg, rgba(0, 0, 0, 0.46), rgba(0, 0, 0, 0.82)),
    radial-gradient(circle at 47% 45%, rgba(255, 221, 0, 0.13), transparent 42%);
  z-index: -1;
`;

const screenClass = css`
  width: min(78rem, calc(100vw - 2rem));
  height: 100%;
  margin: 0 auto;
  padding: 0.55rem 0 0.8rem;
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
  box-sizing: border-box;
  min-height: 0;

  @media (max-width: 900px) {
    width: min(100% - 1rem, 42rem);
    height: auto;
    min-height: calc(100dvh - 5rem);
    padding: 0.5rem 0 1rem;
  }
`;

const topClass = css`
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 1rem;
  align-items: end;

  @media (max-width: 760px) {
    align-items: start;
    grid-template-columns: 1fr;
  }
`;

const eyebrowClass = css`
  margin-bottom: 0.22rem;
  color: var(--primary-normal);
  font-size: var(--font-size-caption);
  font-weight: var(--font-weight-bold);
`;

const titleClass = css`
  font-size: clamp(1.55rem, 3.5vw, 2.55rem);
  line-height: 1.05;
  font-weight: var(--font-weight-bold);
`;

const heroCopyClass = css`
  width: min(48rem, 100%);
  margin-top: 0.32rem;
  color: var(--grey-90);
  font-size: var(--font-size-caption);
  line-height: 1.45;

  @media (max-width: 560px) {
    font-size: 0.82rem;
    line-height: 1.35;
  }
`;

const packingBarClass = css`
  width: min(48rem, 100%);
  margin-top: 0.46rem;
  display: flex;
  align-items: center;
  gap: 0.36rem;
  flex-wrap: wrap;
`;

const packingLabelClass = css`
  color: var(--primary-normal);
  font-size: var(--font-size-caption);
  font-weight: var(--font-weight-bold);
`;

const packingChipClass = css`
  padding: 0.24rem 0.48rem;
  border-radius: 999px;
  border: 1px solid var(--grey-opacity-white-80);
  background: var(--grey-opacity-40);
  color: var(--grey-100);
  font-size: 0.74rem;
  line-height: 1;
`;

const packingProgressClass = css`
  flex: 1 1 9rem;
  max-width: 13rem;
  min-width: 7rem;
  height: 0.42rem;
  border-radius: 999px;
  background: var(--grey-opacity-50);
  overflow: hidden;
  border: 1px solid var(--grey-opacity-white-80);
`;

const packingProgressFillClass = css`
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--primary-normal);
  transition: width 0.1s linear;
`;

const controlsClass = css`
  display: flex;
  align-items: flex-end;
  justify-content: flex-end;
  gap: 0.5rem;
  flex-wrap: wrap;

  @media (max-width: 760px) {
    justify-content: flex-start;
  }

  @media (max-width: 520px) {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    width: 100%;
  }
`;

const fieldClass = css`
  display: flex;
  flex-direction: column;
  gap: 0.24rem;
  min-width: 7.2rem;
  color: var(--grey-80);
  font-size: 0.72rem;
  font-weight: var(--font-weight-bold);

  @media (max-width: 520px) {
    min-width: 0;
  }
`;

const inputClass = css`
  height: 2.14rem;
  min-width: 0;
  border: 1px solid var(--grey-opacity-white-70);
  border-radius: 999px;
  padding: 0 0.74rem;
  background: var(--grey-opacity-40);
  color: var(--grey-100);
  font: inherit;
  font-size: 0.82rem;
  outline: none;
  color-scheme: dark;

  &:focus {
    border-color: var(--primary-normal);
  }
`;

const dateSegmentClass = css`
  display: grid;
  grid-template-columns: repeat(3, minmax(3.8rem, 1fr));
  gap: 0.28rem;
`;

const dateOptionClass = css`
  height: 2.14rem;
  min-width: 0;
  border: 1px solid var(--grey-opacity-white-70);
  border-radius: 999px;
  padding: 0 0.5rem;
  background: var(--grey-opacity-40);
  color: var(--grey-100);
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.24rem;
  white-space: nowrap;
  font: inherit;
  font-size: 0.78rem;
  transition:
    border-color 0.16s ease,
    background 0.16s ease,
    color 0.16s ease;

  &:hover {
    border-color: var(--primary-normal);
  }

  small {
    color: var(--grey-70);
    font-size: 0.68rem;
    font-weight: var(--font-weight-regular);
  }
`;

const dateOptionActiveClass = css`
  border-color: var(--primary-normal);
  background: var(--primary-normal);
  color: var(--grey-0);

  small {
    color: var(--grey-0);
  }
`;

const layoutClass = css`
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(18rem, 0.78fr) minmax(0, 1.22fr);
  gap: 0.75rem;
  align-items: start;

  @media (max-width: 900px) {
    grid-template-columns: 1fr;
    gap: 0.65rem;
    align-items: stretch;
  }
`;

const panelBaseStyle = `
  min-height: 0;
  border-radius: 0.5rem;
  border: 1px solid var(--grey-opacity-white-80);
  background: var(--grey-opacity-white-90);
  backdrop-filter: blur(1.1rem);
`;

const coursePanelClass = css`
  ${panelBaseStyle}
  position: relative;
  padding: 0.6rem;
  height: 31rem;
   box-sizing: border-box;
  display: grid;
  grid-template-rows: auto minmax(12rem, 1fr) auto;
  gap: 0.45rem;
  overflow: hidden;

  @media (max-width: 900px) {
    height: auto;
    min-height: 0;
    grid-template-rows: auto minmax(15rem, 42vw) auto;
  }

  @media (max-width: 560px) {
    grid-template-rows: auto minmax(12rem, 52vw) auto;
  }
`;

const courseBgClass = css`
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: blur(0.02rem);
  opacity: 0.46;
  transform: scale(1.06);
  pointer-events: none;
`;

const courseBgShadeClass = css`
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(0, 0, 0, 0.18), rgba(0, 0, 0, 0.36));
  pointer-events: none;
`;

const courseContentClass = css`
  position: relative;
  z-index: 1;
  min-height: 0;
  display: contents;
`;

const courseHeadingClass = css`
  position: relative;
  z-index: 1;
  display: flex;
  justify-content: space-between;
  gap: 0.8rem;
  align-items: flex-start;

  h2 {
    font-size: var(--font-size-label);
    font-weight: var(--font-weight-bold);
  }

  p {
    margin-top: 0.08rem;
    color: var(--grey-80);
    font-size: var(--font-size-caption);
  }

  @media (max-width: 560px) {
    h2 {
      font-size: var(--font-size-body);
    }

    p {
      font-size: 0.8rem;
    }
  }
`;

const courseImageShellClass = css`
  position: relative;
  z-index: 1;
  min-height: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 0.4rem;
  background: transparent;
`;

const courseVisualClass = css`
  width: min(100%, 23.5rem);
  height: 100%;
  object-fit: contain;
  opacity: 1;
  filter: none;
`;

const sunClass = css`
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 0.35rem;

  span {
    display: block;
    color: var(--grey-80);
    font-size: 0.72rem;
  }

  strong {
    display: block;
    margin-top: 0.1rem;
    font-size: 0.84rem;
    font-weight: var(--font-weight-bold);
  }

  @media (max-width: 640px) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
`;

const metricClass = css`
  min-width: 0;
  padding: 0.38rem 0.46rem;
  border-radius: 0.42rem;
  background: var(--grey-opacity-50);
`;

const weatherPanelClass = css`
  min-height: 0;
  height: 31rem;
  display: grid;
  grid-template-rows: 15rem 15.4rem;
  gap: 0.6rem;

  @media (max-width: 900px) {
    height: auto;
    grid-template-rows: auto auto;
  }
`;

const comparePanelClass = css`
  ${panelBaseStyle}
  padding: 0.78rem 0.9rem 0.9rem;
  overflow: visible;

  @media (max-width: 900px) {
    overflow: visible;
  }
`;

const panelTitleClass = css`
  display: flex;
  justify-content: space-between;
  gap: 1rem;
  align-items: flex-start;
  margin-bottom: 0.45rem;

  h2 {
    font-size: var(--font-size-body);
    font-weight: var(--font-weight-bold);
  }

  p {
    margin-top: 0.15rem;
    color: var(--grey-80);
    font-size: var(--font-size-caption);
  }

  @media (max-width: 560px) {
    h2 {
      font-size: 1rem;
    }

    p {
      font-size: 0.78rem;
    }
  }
`;

const chartClass = css`
  display: grid;
  grid-template-columns: 0.9fr 1.1fr;
  gap: 1.05rem;
  min-height: 0;
  align-items: end;

  @media (max-width: 640px) {
    grid-template-columns: 1fr;
  }
`;

const barChartClass = css`
  min-height: 0;

  @media (max-width: 900px) {
    min-height: 8rem;
  }
`;

const tempGapClass = css`
  display: block;
  margin-top: 0.2rem;
  color: var(--grey-100);
  font-size: 1.3rem;
  line-height: 1.2;
  font-weight: var(--font-weight-bold);
`;

const tempScaleClass = css`
  margin-top: 0.3rem;
  height: 4.9rem;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 0.6rem;
  align-items: center;
  color: var(--grey-80);
  font-size: var(--font-size-caption);
  line-height: 1;
`;

const tempTrackClass = css`
  position: relative;
  height: 0.3rem;
  border-radius: 999px;
  background: var(--grey-opacity-white-80);
`;

const tempGapLineClass = css`
  position: absolute;
  inset-block: 0;
  background: var(--grey-100);
`;

const tempPointClass = css`
  position: absolute;
  top: 50%;
  width: 0.95rem;
  height: 0.95rem;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  box-shadow: 0 0 0 2px var(--grey-0);
`;

const tempLabelClass = css`
  position: absolute;
  transform: translateX(-50%);
  white-space: nowrap;

  strong {
    margin-left: 0.28rem;
    color: var(--grey-100);
    font-size: 1.05rem;
    font-weight: var(--font-weight-bold);
  }
`;

// 두 온도가 가까워도 글자가 겹치지 않게 산 아래는 선 위, 정상은 선 아래에 적는다.
const surfaceLabelClass = css`
  bottom: 0.75rem;
`;

const summitLabelClass = css`
  top: 0.75rem;
`;

const surfaceBarClass = css`
  background: var(--accent-weather-cloudy);
`;

const summitBarClass = css`
  background: var(--primary-normal);
`;

const windRowsClass = css`
  display: flex;
  flex-direction: column;
  gap: 0.52rem;
  margin-top: 0.35rem;
`;

const windRowClass = css`
  span {
    display: block;
    margin-bottom: 0.16rem;
    color: var(--grey-80);
    font-size: var(--font-size-caption);
  }
`;

const windTrackClass = css`
  height: 1.55rem;
  border-radius: 999px;
  background: var(--grey-opacity-50);
  overflow: hidden;
`;

const windFillClass = css`
  height: 100%;
  border-radius: 999px;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  min-width: 0;
  padding-right: 0.42rem;
  box-sizing: border-box;
  color: var(--grey-0);
  font-size: 0.68rem;
  font-weight: var(--font-weight-bold);
  white-space: nowrap;
`;

const routeLineClass = css`
  position: relative;
  min-height: 0;
  height: 100%;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.6rem;
  align-items: center;
  padding: 0.15rem 0 0.05rem;
  box-sizing: border-box;

  @media (max-width: 760px) {
    grid-template-columns: 1fr;
    padding: 0;

    svg {
      display: none;
    }
  }
`;

const routeCurveClass = css`
  position: absolute;
  inset: -0.15rem 0.25rem 0.05rem;
  width: calc(100% - 0.5rem);
  height: calc(100% - 0.25rem);
  pointer-events: none;
  z-index: 0;
  overflow: visible;

  path:first-of-type {
    stroke: rgba(255, 255, 255, 0.18);
    stroke-width: 18;
    stroke-linecap: round;
  }

  path:last-of-type {
    stroke: var(--primary-normal);
    stroke-width: 5;
    stroke-linecap: round;
    filter: drop-shadow(0 0 0.45rem rgba(255, 221, 0, 0.32));
  }
`;

const weatherCardClass = css`
  position: relative;
  min-height: 0;
  height: 10.2rem;
  padding: 0.86rem 0.78rem;
  border-radius: 0.5rem;
  border: 1px solid var(--grey-opacity-white-80);
  background: var(--grey-opacity-white-90);
  backdrop-filter: blur(1rem);
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  z-index: 1;
  transition: transform 0.2s ease;

  @media (max-width: 760px) {
    height: auto;
    min-height: 8.8rem;
    transform: none;
  }
`;

const routeBaseCardClass = css`
  transform: translateY(2.65rem);
`;

const routeSummitCardClass = css`
  transform: translateY(-2.25rem);
`;

const markerClass = css`
  flex: 0 0 auto;
  width: 1.9rem;
  height: 1.9rem;
  display: grid;
  place-items: center;
  margin: 0;
  border-radius: 50%;
  background: var(--primary-normal);
  color: var(--grey-0);
  font-size: 0.62rem;
  font-weight: var(--font-weight-bold);
`;

const cardTopClass = css`
  display: flex;
  justify-content: space-between;
  gap: 0.58rem;
  align-items: center;
`;

const cardTitleRowClass = css`
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 0.52rem;
`;

const cardTitleClass = css`
  min-width: 0;

  h3 {
    font-size: 1.08rem;
    font-weight: var(--font-weight-bold);
  }

  p {
    margin-top: 0.08rem;
    color: var(--grey-80);
    font-size: var(--font-size-caption);
  }

  @media (max-width: 560px) {
    p {
      font-size: 0.78rem;
    }
  }
`;

const tempWrapClass = css`
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 0.14rem;
`;

const tempClass = css`
  font-size: 1.42rem;
  font-weight: var(--font-weight-bold);
`;

const badgeBaseStyle = `
  display: inline-flex;
  margin-top: 0;
  padding: 0.22rem 0.48rem;
  border-radius: 999px;
  font-size: 0.72rem;
  font-weight: var(--font-weight-bold);
`;

const goodBadgeClass = css`
  ${badgeBaseStyle}
  background: var(--status-regular-good);
  color: var(--status-normal-good);
`;

const averageBadgeClass = css`
  ${badgeBaseStyle}
  background: var(--status-regular-average);
  color: #8a5200;
`;

const badBadgeClass = css`
  ${badgeBaseStyle}
  background: var(--status-regular-bad);
  color: var(--status-normal-bad);
`;

const cardStatsClass = css`
  margin-top: 0.3rem;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.3rem;

  p {
    min-width: 0;
    padding: 0.28rem 0.46rem;
    border-radius: 0.38rem;
    background: var(--grey-opacity-50);
    font-size: 0.68rem;
    color: var(--grey-80);
  }

  strong {
    display: block;
    margin-top: 0.12rem;
    color: var(--grey-100);
    font-size: 0.82rem;
  }
`;

const precipitationRowClass = css`
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  white-space: nowrap;

  strong {
    margin-top: 0;
  }
`;
</script>

<template>
  <main :class="pageClass">
    <img :class="bgClass" :src="bgFixed" alt="" />
    <div :class="shadeClass" />
    <section :class="screenClass">
      <header :class="topClass">
        <div>
          <p :class="eyebrowClass">{{ mountainName }} · {{ formattedStart }}</p>
          <h1 :class="titleClass">{{ courseName }}</h1>
          <p :class="heroCopyClass">{{ recommendation }}</p>
          <div :class="packingBarClass" :title="packingStatusMessage">
            <span :class="packingLabelClass">준비물 추천</span>
            <template v-if="isAiPackingReady">
              <span v-for="item in packingPreviewItems" :key="item" :class="packingChipClass">{{ item }}</span>
            </template>
            <template v-else>
              <span :class="packingChipClass">{{ packingStatusMessage }}</span>
            </template>
            <span v-if="shouldShowPackingProgress" :class="packingProgressClass">
              <span :class="packingProgressFillClass" :style="{ width: `${packingRecommendationProgress}%` }" />
            </span>
          </div>
        </div>
        <div :class="controlsClass">
          <label :class="fieldClass">
            <span>출발일</span>
            <div :class="dateSegmentClass" role="group" aria-label="출발일 선택">
              <button
                v-for="option in startDateOptions"
                :key="option.id"
                type="button"
                :class="[dateOptionClass, selectedStartDate === option.date && dateOptionActiveClass]"
                @click="selectedStartDate = option.date"
              >
                {{ option.label }}
                <small>{{ option.caption }}</small>
              </button>
            </div>
          </label>
          <label :class="fieldClass">
            <span>출발 시간</span>
            <select v-model="selectedStartTime" :class="inputClass">
              <option v-for="time in departureTimeOptions" :key="time" :value="time">{{ time }}</option>
            </select>
          </label>
        </div>
      </header>

      <div :class="layoutClass">
        <aside :class="coursePanelClass">
          <img v-if="mountainHeroImageUrl" :class="courseBgClass" :src="mountainHeroImageUrl" alt="" />
          <div :class="courseBgShadeClass" />
          <div :class="courseContentClass">
            <div :class="courseHeadingClass">
              <div>
                <h2>{{ mountainName === 'TODAY UP' ? '선택한 산' : mountainName }}</h2>
                <p>{{ courseName === '산행 예보' ? '코스 정보' : courseName }}</p>
              </div>
              <span v-if="surfaceCard" :class="activityClass(surfaceCard.hikingActivity)">{{ surfaceCard.hikingActivity }}</span>
            </div>
            <div :class="courseImageShellClass">
              <img v-if="courseHeroImageUrl" :class="courseVisualClass" :src="courseHeroImageUrl" :alt="courseName" />
            </div>
            <div :class="sunClass">
              <div :class="metricClass">
                <span>일출</span>
                <strong>{{ sunrise }}</strong>
              </div>
              <div :class="metricClass">
                <span>일몰</span>
                <strong>{{ sunset }}</strong>
              </div>
              <div :class="metricClass">
                <span>고도</span>
                <strong>{{ courseAltitude ?? '-' }}m</strong>
              </div>
              <div :class="metricClass">
                <span>최저/최고</span>
                <strong>{{ temperatureRange }}</strong>
              </div>
              <div :class="metricClass">
                <span>날씨</span>
                <strong>{{ surfaceCard?.skyDescription ?? '--' }}</strong>
              </div>
            </div>
          </div>
        </aside>

        <section :class="weatherPanelClass">
          <section :class="comparePanelClass">
            <div :class="panelTitleClass">
              <div>
                <h2>{{ mountainName === 'TODAY UP' ? '산' : mountainName }} 정상 · 산 아래 비교</h2>
                <p>{{ courseName === '산행 예보' ? '선택 코스' : courseName }} 기준{{ compareTimes }}</p>
              </div>
            </div>

            <div :class="chartClass">
              <div :class="barChartClass">
                <p>기온</p>
                <strong :class="tempGapClass">{{ temperatureGap }}</strong>
                <div v-if="temperaturePoints" :class="tempScaleClass">
                  <span>{{ temperaturePoints.scale.min }}°</span>
                  <div :class="tempTrackClass">
                    <div v-if="temperatureGapStyle" :class="tempGapLineClass" :style="temperatureGapStyle" />
                    <template v-for="point in temperaturePoints.points" :key="point.key">
                      <div
                        :class="[tempPointClass, point.key === 'summit' ? summitBarClass : surfaceBarClass]"
                        :style="{ left: `${point.left}%` }"
                      />
                      <span
                        :class="[tempLabelClass, point.key === 'summit' ? summitLabelClass : surfaceLabelClass]"
                        :style="{ left: `${point.left}%` }"
                      >{{ point.name }}<strong>{{ point.temperature }}°</strong></span>
                    </template>
                  </div>
                  <span>{{ temperaturePoints.scale.max }}°</span>
                </div>
              </div>

              <div :class="barChartClass">
                <p>바람</p>
                <div :class="windRowsClass">
                  <div :class="windRowClass">
                    <span>산 아래</span>
                    <div :class="windTrackClass">
                      <div :class="[windFillClass, surfaceBarClass]" :style="{ width: `${surfaceWindWidth}%` }">{{ surfaceCard ? `${surfaceCard.windSpeed}m/s` : '--' }}</div>
                    </div>
                  </div>
                  <div :class="windRowClass">
                    <span>정상</span>
                    <div :class="windTrackClass">
                      <div :class="[windFillClass, summitBarClass]" :style="{ width: `${summitWindWidth}%` }">{{ summitCard ? `${summitCard.windSpeed}m/s` : '--' }}</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </section>

          <div :class="routeLineClass">
            <svg :class="routeCurveClass" viewBox="0 0 1000 220" preserveAspectRatio="none" aria-hidden="true">
              <path d="M 70 165 C 250 165 310 54 500 54 C 690 54 750 165 930 165" fill="none" />
              <path d="M 70 165 C 250 165 310 54 500 54 C 690 54 750 165 930 165" fill="none" />
            </svg>
            <article
              v-for="item in displayCards"
              :key="item.key"
              :class="[weatherCardClass, item.key === 'arrival' ? routeSummitCardClass : routeBaseCardClass]"
            >
              <div :class="cardTopClass">
                <div :class="cardTitleRowClass">
                  <div :class="markerClass">{{ item.marker }}</div>
                  <div :class="cardTitleClass">
                    <h3>{{ item.title }}</h3>
                    <p>{{ item.card ? `${formatHour(item.dateTime ?? item.card.dateTime)} · ${item.card.skyDescription}` : data ? `예보 ${NO_DATA}` : '예보 로딩 중' }}</p>
                  </div>
                </div>
                <div :class="tempWrapClass">
                  <strong :class="tempClass">{{ item.card ? `${item.card.temperature}°` : '--' }}</strong>
                  <span v-if="item.card" :class="activityClass(item.card.hikingActivity)">{{ item.card.hikingActivity }}</span>
                </div>
              </div>
              <div :class="cardStatsClass">
                <p>체감<strong>{{ item.card ? `${item.card.apparentTemperature}°` : '--' }}</strong></p>
                <p>바람<strong>{{ item.card ? `${item.card.windSpeed}m/s` : '--' }}</strong></p>
                <p>습도<strong>{{ item.card ? `${item.card.humidity}%` : '--' }}</strong></p>
                <p :class="precipitationRowClass">{{ item.card ? precipitationProbabilityLabel(item.card) : '강수' }}<strong>{{ item.card ? precipitationLabel(item.card) : '--' }}</strong></p>
              </div>
            </article>
          </div>
        </section>
      </div>
    </section>
  </main>
</template>
