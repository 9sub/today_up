<script setup lang="ts">
import { computed, ref } from 'vue';
import useCourseForecast from '../../composables/useCourseForecast';
import type { HikingCandidate } from '../../types/hikingTypes';
import { dayLabel, midtermRegionLabel, midtermSummary, noForecastLabel, timeLabel, weatherSummary } from '../../utils/hiking';
import BaseSheet from './BaseSheet.vue';
import CourseWeather from './CourseWeather.vue';
import WeatherIcon from './WeatherIcon.vue';

const props = defineProps<{ candidate: HikingCandidate }>();

// 지난 날짜는 예보를 묻지 않는다.
const forecastQuery = useCourseForecast(
  computed(() => (props.candidate.past ? 0 : props.candidate.courseId)),
  computed(() => props.candidate.startAt),
);
const isDetailOpen = ref(false);

const summary = computed(() => (forecastQuery.data.value ? weatherSummary(forecastQuery.data.value) : null));
const midterm = computed(() => forecastQuery.data.value?.midtermForecast ?? null);
const midtermLine = computed(() => (midterm.value ? midtermSummary(midterm.value) : null));
const emptyMessage = computed(() => {
  if (props.candidate.past) return '지난 날짜예요';
  if (forecastQuery.data.value) return noForecastLabel(props.candidate.startAt);
  return forecastQuery.isError.value ? '날씨를 불러오지 못했어요' : '날씨를 확인하고 있어요';
});
</script>

<template>
  <div class="tg-row">
    <template v-if="summary">
      <p>
        <WeatherIcon :name="summary.iconName" />
        <span>
          {{ summary.label }}<template v-if="summary.cautions.length">, <em>{{ summary.cautions.join(', ') }}</em></template>
        </span>
      </p>
      <button type="button" @click="isDetailOpen = true">자세히</button>
    </template>
    <template v-else-if="midterm && midtermLine">
      <p>
        <WeatherIcon :name="midtermLine.iconName" />
        <span>{{ midtermLine.label }}</span>
      </p>
      <span class="region">{{ midtermRegionLabel(midterm) }}</span>
    </template>
    <p v-else class="empty">{{ emptyMessage }}</p>
  </div>
  <BaseSheet
    v-if="isDetailOpen && forecastQuery.data.value"
    :title="`${candidate.mountainName} 날씨`"
    @close="isDetailOpen = false"
  >
    <p class="tg-sub">{{ dayLabel(candidate.startAt) }} {{ timeLabel(candidate.startAt) }} 출발, {{ candidate.courseName }}</p>
    <CourseWeather class="detail" :forecast="forecastQuery.data.value" />
  </BaseSheet>
</template>

<style scoped>
.tg-row {
  min-height: 1.6rem;
}

p {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  font-size: 0.90625rem;
  font-weight: 500;
  line-height: 1.4;
  word-break: keep-all;
}

.empty {
  color: var(--grey-70);
}

.region {
  flex: none;
  color: var(--grey-70);
  font-size: 0.8125rem;
}

em {
  color: #ff9d9d;
}

button {
  flex: none;
  margin: -0.5rem;
  padding: 0.5rem;
  border: 0;
  background: none;
  color: var(--grey-70);
  font-size: 0.8125rem;
  cursor: pointer;
}

.detail {
  margin-top: 1.25rem;
}
</style>
