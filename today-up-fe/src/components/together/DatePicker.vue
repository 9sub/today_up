<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { weekdayLabel } from '../../utils/hiking';

/** 휴대폰에서는 옆으로 넘기는 날짜 줄, PC에서는 한 달 달력. */
defineProps<{ isWide: boolean }>();
const model = defineModel<Date>({ required: true });

const STRIP_DAYS = 90;
const WEEK = ['월', '화', '수', '목', '금', '토', '일'];

const today = startOfDay(new Date());
// 서버는 지금부터 1년 안의 출발만 받는다.
const lastDay = new Date(today.getFullYear() + 1, today.getMonth(), today.getDate() - 1);
const strip = Array.from({ length: STRIP_DAYS }, (_, index) => addDays(today, index));
const stripElement = ref<HTMLElement>();

const month = ref(new Date(model.value.getFullYear(), model.value.getMonth(), 1));
const blanks = computed(() => (month.value.getDay() + 6) % 7);
const days = computed(() => {
  const { year, index } = { year: month.value.getFullYear(), index: month.value.getMonth() };
  return Array.from({ length: new Date(year, index + 1, 0).getDate() }, (_, day) => new Date(year, index, day + 1));
});
const hasPrevious = computed(() => month.value > today);
const hasNext = computed(() => addMonths(month.value, 1) <= lastDay);

onMounted(() => {
  stripElement.value?.querySelector('[aria-pressed="true"]')?.scrollIntoView({ block: 'nearest', inline: 'center' });
});

function startOfDay(date: Date) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate());
}

function addDays(date: Date, count: number) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + count);
}

function addMonths(date: Date, count: number) {
  return new Date(date.getFullYear(), date.getMonth() + count, 1);
}

const isSelected = (date: Date) => date.getTime() === model.value.getTime();
const monthLabel = (date: Date) => `${date.getFullYear()}년 ${date.getMonth() + 1}월`;
const fullLabel = (date: Date) => `${monthLabel(date)} ${date.getDate()}일 ${weekdayLabel(date)}요일`;
</script>

<template>
  <div v-if="isWide">
    <div class="tg-row head">
      <span class="tg-label">날짜</span>
      <span class="month">
        <button type="button" aria-label="이전 달" :disabled="!hasPrevious" @click="month = addMonths(month, -1)">‹</button>
        {{ monthLabel(month) }}
        <button type="button" aria-label="다음 달" :disabled="!hasNext" @click="month = addMonths(month, 1)">›</button>
      </span>
    </div>
    <div class="calendar">
      <small v-for="name in WEEK" :key="name">{{ name }}</small>
      <span v-for="blank in blanks" :key="`blank-${blank}`" />
      <button
        v-for="date in days"
        :key="date.getTime()"
        type="button"
        :aria-label="fullLabel(date)"
        :aria-pressed="isSelected(date)"
        :disabled="date < today || date > lastDay"
        @click="model = date"
      >{{ date.getDate() }}</button>
    </div>
  </div>
  <div v-else>
    <div class="tg-row head">
      <span class="tg-label">날짜</span>
      <span class="tg-label">{{ monthLabel(model) }}</span>
    </div>
    <div ref="stripElement" class="strip">
      <button
        v-for="date in strip"
        :key="date.getTime()"
        type="button"
        :aria-label="fullLabel(date)"
        :aria-pressed="isSelected(date)"
        @click="model = date"
      >
        <small>{{ date.getDate() === 1 ? `${date.getMonth() + 1}월` : weekdayLabel(date) }}</small>{{ date.getDate() }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.head {
  margin-bottom: 0.5rem;
}

.month {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  font-size: 0.875rem;
  font-weight: 500;
}

button {
  padding: 0;
  border: 0;
  background: none;
  color: var(--grey-100);
  cursor: pointer;
}

button:disabled {
  color: var(--grey-40);
  cursor: default;
}

button:focus-visible {
  outline: 2px solid var(--grey-100);
  outline-offset: -2px;
}

.month button {
  width: 1.75rem;
  height: 1.75rem;
  font-size: 1.1rem;
}

.calendar {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  text-align: center;
}

.calendar small {
  padding: 0.25rem 0 0.4rem;
  color: var(--grey-70);
  font-size: 0.78rem;
}

.calendar button {
  height: 2.1rem;
  border-radius: 0.625rem;
  font-size: 0.9375rem;
  font-weight: 500;
}

.strip {
  display: flex;
  gap: 0.25rem;
  overflow-x: auto;
  margin: 0 -1.25rem;
  padding: 0 1.25rem;
  scrollbar-width: none;
}

.strip button {
  flex: 0 0 2.9rem;
  padding: 0.5rem 0;
  border-radius: 0.75rem;
  font-size: 1rem;
  font-weight: 700;
}

.strip small {
  display: block;
  margin-bottom: 0.25rem;
  color: var(--grey-70);
  font-size: 0.72rem;
  font-weight: 400;
}

button[aria-pressed='true'] {
  background: var(--primary-normal);
  color: var(--grey-0);
  font-weight: 700;
}

button[aria-pressed='true'] small {
  color: inherit;
}
</style>
