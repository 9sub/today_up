<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { css } from '@emotion/css';
import BaseSearchBar from '../components/BaseSearchBar.vue';
import MountainCard from '../components/MountainCard.vue';
import useMountainsData from '../composables/useMountainsData';
import useCoursesData from '../composables/useCoursesData';
import { useCurrentWarnings } from '../composables/useWarnings';
import { refactorCoursesDataToOptions, refactorMountainDataToOptions } from '../utils/utils';
import bg from '../assets/bg.png';

const router = useRouter();
const isOpen = ref(false);
const selectedMountainId = ref(0);
const selectedCourseId = ref(0);
const selectedWeekdayId = ref(1);
const hoveredCardId = ref<number | null>(null);
const flippedCardId = ref<number | null>(null);

const mountainsQuery = useMountainsData();
const coursesQuery = useCoursesData(selectedMountainId);
const warningsQuery = useCurrentWarnings();

const mountains = computed(() => mountainsQuery.data.value ?? []);
// 특보를 확인하지 못했으면 null이다. 빈 목록은 "특보 없음"이라는 뜻이다.
const warningsByMountain = computed(() => {
  const current = warningsQuery.data.value;
  if (warningsQuery.isError.value || !current?.available) return null;
  return new Map(current.mountains.map((mountain) => [mountain.mountainId, mountain.warnings]));
});
const warningsOf = (mountainId: number) =>
  warningsByMountain.value ? warningsByMountain.value.get(mountainId) ?? [] : null;
const mountainsMessage = computed(() => {
  if (mountains.value.length) return '';
  if (mountainsQuery.isPending.value) return '산 정보를 불러오는 중입니다.';
  return mountainsQuery.isError.value ? '산 정보를 불러오지 못했습니다.' : '산 정보 없음';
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

const messageClass = css`
  position: relative;
  z-index: 1;
  padding: 3rem 2rem;
  text-align: center;
  color: var(--grey-100);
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
    <p v-if="mountainsMessage" :class="messageClass">{{ mountainsMessage }}</p>
    <section v-else :class="cardsClass" @mouseleave="hoveredCardId = null">
      <MountainCard
        v-for="mountain in mountains"
        :key="mountain.mountainId"
        v-bind="mountain"
        :warnings="warningsOf(mountain.mountainId)"
        :is-warnings-loading="warningsQuery.isPending.value"
        :is-hovered="activeCardId === mountain.mountainId"
        :is-dimmed="activeCardId !== null && activeCardId !== mountain.mountainId"
        @mouseenter="hoveredCardId = mountain.mountainId"
        @click="cardClickHandler(mountain.mountainId)"
      />
    </section>
  </main>
</template>
