<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { css } from '@emotion/css';
import BaseSearchBar from '../components/BaseSearchBar.vue';
import MountainCard from '../components/MountainCard.vue';
import useMountainsData from '../composables/useMountainsData';
import useCoursesData from '../composables/useCoursesData';
import { refactorCoursesDataToOptions, refactorMountainDataToOptions } from '../utils/utils';
import type { MountainData } from '../types/mountainTypes';
import bg from '../assets/bg.png';
import mainImg from '../assets/mainImg.png';

const router = useRouter();
const isOpen = ref(false);
const selectedMountainId = ref(0);
const selectedCourseId = ref(0);
const selectedWeekdayId = ref(1);
const hoveredCardId = ref<number | null>(null);
const flippedCardId = ref<number | null>(null);

const fallbackMountains: MountainData[] = [
  {
    mountainId: 1,
    mountainName: '북한산',
    mountainImageUrl: mainImg,
    mountainDescription: '오늘의 산 날씨를 확인할 수 있습니다.',
    weatherMetric: {
      precipitationType: 'NONE',
      sky: 'SUNNY',
      surfaceTemperature: 24,
      topTemperature: 19,
      surfaceWindSpeed: 1.6,
      topWindSpeed: 2.3,
    },
  },
  {
    mountainId: 2,
    mountainName: '관악산',
    mountainImageUrl: mainImg,
    mountainDescription: '코스를 선택해 예보 화면으로 이동합니다.',
    weatherMetric: {
      precipitationType: 'NONE',
      sky: 'CLOUDY',
      surfaceTemperature: 23,
      topTemperature: 18,
      surfaceWindSpeed: 1.4,
      topWindSpeed: 2.1,
    },
  },
];

const mountainsQuery = useMountainsData();
const coursesQuery = useCoursesData(selectedMountainId);
const alerts = ref<{ area: string; type: string; level: string; message: string }[]>([]);

const mountains = computed(() => {
  const source = mountainsQuery.data.value?.length ? mountainsQuery.data.value : fallbackMountains;
  return source.map((mountain) => ({
    ...mountain,
    safetyAlert: alerts.value.find((alert) => alert.area.includes(mountain.mountainName) || mountain.mountainName.includes(alert.area)),
  }));
});
const mountainOptions = computed(() => refactorMountainDataToOptions(mountains.value));
const activeCardId = computed(() => hoveredCardId.value ?? flippedCardId.value);
const courseOptions = computed(() => {
  if (coursesQuery.data.value?.length) return refactorCoursesDataToOptions(coursesQuery.data.value);
  return selectedMountainId.value ? [{ id: selectedMountainId.value, name: '대표 코스' }] : [];
});

watch(selectedMountainId, () => {
  selectedCourseId.value = 0;
});

onMounted(() => {
  fetch('/api/dev/safety-alerts')
    .then((res) => (res.ok ? res.json() : []))
    .then((data) => {
      alerts.value = Array.isArray(data) ? data : [];
    })
    .catch(() => {
      alerts.value = [];
    });
});

const weekdayOptions = [
  { id: 1, name: '오늘' },
  { id: 2, name: '내일' },
  { id: 3, name: '모레' },
];

const submit = () => {
  const isValid = selectedMountainId.value !== 0 && selectedCourseId.value !== 0;
  isOpen.value = !isValid;
  if (!isValid) return;
  router.push({
    path: '/forecast',
    query: {
      mountainId: selectedMountainId.value,
      courseId: selectedCourseId.value,
      weekdayId: selectedWeekdayId.value,
    },
  });
};

const cardClickHandler = (mountainId: number) => {
  selectedMountainId.value = mountainId;
  flippedCardId.value = flippedCardId.value === mountainId ? null : mountainId;
};

const pageClass = css`
  width: 100%;
  min-height: calc(100dvh - 5rem);
  position: relative;
`;

const backgroundClass = css`
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: 0;
  pointer-events: none;
  user-select: none;
`;

const dimClass = css`
  position: fixed;
  inset: 0;
  opacity: 0.7;
  background: linear-gradient(180deg, #000 0%, rgba(0, 0, 0, 0) 100%);
  z-index: 10;
`;

const searchClass = computed(() => css`
  position: relative;
  z-index: 20;
  width: max-content;
  margin: 0 auto;
  padding-top: 1rem;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  gap: 2rem;
  transform: ${isOpen.value ? 'translate(0, 2rem) scale(1.1)' : 'translate(0, 0)'};
  transition: transform 350ms ease;
`);

const cardsClass = css`
  position: relative;
  z-index: 1;
  display: flex;
  gap: 1rem;
  overflow-x: auto;
  padding: 3rem 2rem 1.5rem;
  width: 100%;
  box-sizing: border-box;
  scrollbar-width: none;
`;
</script>

<template>
  <main :class="pageClass">
    <img :class="backgroundClass" :src="bg" alt="" />
    <div v-if="isOpen" :class="dimClass" @click="isOpen = false" />
    <div :class="searchClass">
      <BaseSearchBar
        title="어디 날씨를 확인해볼까요?"
        message="산과 코스를 선택해 주세요."
        :mountain-options="mountainOptions"
        :course-options="courseOptions"
        :weekday-options="weekdayOptions"
        :selected-mountain-id="selectedMountainId"
        :selected-course-id="selectedCourseId"
        :selected-weekday-id="selectedWeekdayId"
        @mountain-change="selectedMountainId = $event"
        @course-change="selectedCourseId = $event"
        @weekday-change="selectedWeekdayId = $event"
        @submit="submit"
      />
    </div>
    <section :class="cardsClass" @mouseleave="hoveredCardId = null">
      <MountainCard
        v-for="mountain in mountains"
        :key="mountain.mountainId"
        v-bind="mountain"
        :is-hovered="activeCardId === mountain.mountainId"
        :is-dimmed="activeCardId !== null && activeCardId !== mountain.mountainId"
        @mouseenter="hoveredCardId = mountain.mountainId"
        @click="cardClickHandler(mountain.mountainId)"
      />
    </section>
  </main>
</template>
