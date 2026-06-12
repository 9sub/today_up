<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { css } from '@emotion/css';
import useCourseForecast from '../composables/useCourseForecast';
import type { ForecastCardData } from '../composables/useCourseForecast';
import bgFixed from '../assets/Bg-fixed.png';
import bgScroll from '../assets/Bg-scroll.png';

const route = useRoute();
const courseId = computed(() => Number(route.query.courseId ?? 0));
const startDateTime = ref(new Date().toISOString());
const forecastQuery = useCourseForecast(courseId, startDateTime);

const fallbackCard: ForecastCardData = {
  dateTime: new Date().toISOString(),
  hikingActivity: '좋음',
  temperature: 22,
  apparentTemperature: 21,
  temperatureDescription: '쾌적한 기온입니다.',
  precipitation: '0.0',
  probabilityDescription: '비 가능성이 낮습니다.',
  precipitationType: 'NONE',
  sky: 'SUNNY',
  skyDescription: '맑음',
  windSpeed: 1.2,
  windSpeedDescription: '약한 바람',
  humidity: 55,
  humidityDescription: '적정 습도',
  highestTemperature: 26,
  lowestTemperature: 17,
};

const cards = computed(() => {
  const data = forecastQuery.data.value;
  return [
    { title: '시작지점', ...(data?.startCard ?? fallbackCard) },
    { title: '도착지점', ...(data?.arrivalCard ?? fallbackCard) },
    { title: '조정 도착', ...(data?.adjustedArrivalCard ?? fallbackCard) },
    { title: '하산', ...(data?.descentCard ?? fallbackCard) },
  ];
});

let isScrolling = false;
const handleWheel = (e: WheelEvent) => {
  if (isScrolling) return;
  const pageHeight = window.innerHeight;
  const scrollY = window.scrollY;
  const currentPage = Math.round(scrollY / pageHeight);
  const targetPage = e.deltaY > 0 ? currentPage + 1 : currentPage - 1;
  if (targetPage >= 0 && targetPage <= 1 && targetPage !== currentPage) {
    isScrolling = true;
    window.scrollTo({ top: targetPage * pageHeight, behavior: 'smooth' });
    window.setTimeout(() => {
      isScrolling = false;
    }, 800);
  }
};

onMounted(() => window.addEventListener('wheel', handleWheel, { passive: false }));
onBeforeUnmount(() => window.removeEventListener('wheel', handleWheel));

const heroClass = css`
  position: relative;
  min-height: calc(100dvh - 5rem);
  color: var(--grey-100);
  overflow: hidden;
`;

const heroImgClass = css`
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: -1;
`;

const searchClass = css`
  width: min(75rem, calc(100vw - 2rem));
  margin: 0 auto;
  padding-top: 4rem;
`;

const summaryClass = css`
  margin-top: 3rem;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1rem;

  @media (max-width: 768px) {
    grid-template-columns: 1fr 1fr;
  }
`;

const panelClass = css`
  padding: 1.25rem;
  border-radius: 0.5rem;
  background: rgba(0, 0, 0, 0.52);
  backdrop-filter: blur(0.5rem);
`;

const detailClass = css`
  position: relative;
  z-index: 100;
  background: var(--grey-0);
  min-height: 100dvh;
  color: var(--grey-100);
  padding: 5rem 2rem;
  box-sizing: border-box;
`;

const cardGridClass = css`
  width: min(75rem, 100%);
  margin: 0 auto;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1rem;

  @media (max-width: 900px) {
    grid-template-columns: 1fr 1fr;
  }
`;
</script>

<template>
  <main>
    <section :class="heroClass">
      <img :class="heroImgClass" :src="bgFixed" alt="" />
      <div :class="searchClass">
        <h2>산행 예보</h2>
        <p>{{ forecastQuery.data.value?.recommendComment ?? '선택한 코스의 산행 날씨를 확인해 보세요.' }}</p>
        <div :class="summaryClass">
          <article :class="panelClass">
            <strong>코스 고도</strong>
            <p>{{ forecastQuery.data.value?.courseAltitude ?? '-' }}m</p>
          </article>
          <article :class="panelClass">
            <strong>최저/최고</strong>
            <p>{{ cards[0].lowestTemperature }}° / {{ cards[0].highestTemperature }}°</p>
          </article>
          <article :class="panelClass">
            <strong>활동 지수</strong>
            <p>{{ cards[0].hikingActivity }}</p>
          </article>
          <article :class="panelClass">
            <strong>조정 안내</strong>
            <p>{{ forecastQuery.data.value?.adjustedRecommendComment ?? '일정을 조정하면 더 안전한 산행이 가능합니다.' }}</p>
          </article>
        </div>
      </div>
    </section>
    <section :class="detailClass">
      <img :class="heroImgClass" :src="bgScroll" alt="" />
      <div :class="cardGridClass">
        <article v-for="card in cards" :key="card.title" :class="panelClass">
          <h3>{{ card.title }}</h3>
          <p>{{ card.skyDescription }} · {{ card.temperature }}°</p>
          <p>체감 {{ card.apparentTemperature }}°</p>
          <p>강수 {{ card.precipitation }} · {{ card.probabilityDescription }}</p>
          <p>바람 {{ card.windSpeed }}m/s · 습도 {{ card.humidity }}%</p>
        </article>
      </div>
    </section>
  </main>
</template>
