<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { css } from '@emotion/css';
import BaseSearchBar from '../components/BaseSearchBar.vue';
import ReportCard from '../components/ReportCard.vue';
import useMountainsData from '../composables/useMountainsData';
import useCoursesData from '../composables/useCoursesData';
import useApiQuery from '../composables/useApiQuery';
import { refactorCoursesDataToOptions, refactorMountainDataToOptions } from '../utils/utils';
import type { CardData } from '../types/reportCardTypes';
import bg from '../assets/bg.png';
import mainImg from '../assets/mainImg.png';

const selectedMountainId = ref(0);
const selectedCourseId = ref(0);
const reportType = ref<'WEATHER' | 'SAFE'>('WEATHER');
const mountainsQuery = useMountainsData();
const coursesQuery = useCoursesData(selectedMountainId);

const fallbackCards: CardData[] = [
  {
    reportId: 1,
    reportType: 'WEATHER',
    createdAt: new Date().toISOString(),
    nickname: '등산러',
    userImageUrl: '',
    imageUrl: mainImg,
    content: '코스 상태와 날씨를 공유해 주세요.',
    likeCount: 0,
    weatherKeywords: ['맑음'],
    rainKeywords: [],
    etceteraKeywords: ['쾌적'],
  },
];

const reportQuery = useApiQuery<CardData[]>(
  computed(() => `/card/interaction/report/${selectedCourseId.value}`),
  computed(() => ({ reportType: reportType.value, pageSize: 10 })),
  { enabled: computed(() => selectedCourseId.value !== 0), retry: false },
);

const mountainOptions = computed(() => refactorMountainDataToOptions(mountainsQuery.data.value ?? []));
const courseOptions = computed(() => {
  if (coursesQuery.data.value?.length) return refactorCoursesDataToOptions(coursesQuery.data.value);
  return selectedMountainId.value ? [{ id: selectedMountainId.value, name: '대표 코스' }] : [];
});
const cards = computed(() => reportQuery.data.value?.length ? reportQuery.data.value : fallbackCards);

watch(selectedMountainId, () => {
  selectedCourseId.value = 0;
});

const pageClass = css`
  position: relative;
  width: 100vw;
  min-height: calc(100dvh - 5rem);
  overflow: hidden;
`;

const backgroundClass = css`
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: 0;
`;

const containerClass = css`
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 1rem;
  padding-top: 1rem;
`;

const filterClass = css`
  display: flex;
  gap: 0.5rem;
  justify-content: center;
`;

const chipClass = css`
  border: 0;
  border-radius: 999px;
  padding: 0.75rem 1rem;
  cursor: pointer;
`;

const cardsClass = css`
  display: flex;
  gap: 1rem;
  overflow-x: auto;
  padding: 1rem 2rem 2rem;
`;
</script>

<template>
  <main :class="pageClass">
    <img :class="backgroundClass" :src="bg" alt="" />
    <div :class="containerClass">
      <BaseSearchBar
        title="제보를 확인해볼까요?"
        message="산과 코스를 선택해 주세요."
        :mountain-options="mountainOptions"
        :course-options="courseOptions"
        :selected-mountain-id="selectedMountainId"
        :selected-course-id="selectedCourseId"
        submit-label="검색"
        @mountain-change="selectedMountainId = $event"
        @course-change="selectedCourseId = $event"
        @submit="reportQuery.refetch()"
      />
      <div :class="filterClass">
        <button :class="chipClass" :style="{ background: reportType === 'WEATHER' ? 'var(--primary-normal)' : 'var(--grey-100)' }" @click="reportType = 'WEATHER'">
          날씨 제보
        </button>
        <button :class="chipClass" :style="{ background: reportType === 'SAFE' ? 'var(--primary-normal)' : 'var(--grey-100)' }" @click="reportType = 'SAFE'">
          안전 제보
        </button>
      </div>
      <section :class="cardsClass">
        <ReportCard v-for="card in cards" :key="card.reportId" :card="card" />
      </section>
    </div>
  </main>
</template>
