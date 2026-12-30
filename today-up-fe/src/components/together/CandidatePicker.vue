<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import useCoursesData from '../../composables/useCoursesData';
import useIsWide from '../../composables/useIsWide';
import useMountainsData from '../../composables/useMountainsData';
import type { HikingCandidateDraft } from '../../types/hikingTypes';
import { toStartAt } from '../../utils/hiking';
import DatePicker from './DatePicker.vue';

/** 산, 코스, 날짜, 출발 시간을 골라 후보 하나를 만든다. */
const props = defineProps<{
  candidates: Array<Pick<HikingCandidateDraft, 'courseId' | 'startAt'>>;
  max: number;
  isPending?: boolean;
  errorMessage?: string;
}>();
const emit = defineEmits<{ add: [candidate: HikingCandidateDraft] }>();

const HOURS = Array.from({ length: 10 }, (_, index) => index + 5);

const isWide = useIsWide();
const mountainId = ref(0);
const courseId = ref(0);
const date = ref(nextSaturday());
const hour = ref(9);

const mountainsQuery = useMountainsData();
const coursesQuery = useCoursesData(mountainId);
const mountains = computed(() => mountainsQuery.data.value ?? []);
const courses = computed(() => coursesQuery.data.value ?? []);
const mountain = computed(() => mountains.value.find((item) => item.mountainId === mountainId.value));
const course = computed(() => courses.value.find((item) => item.courseId === courseId.value));

watch(mountains, ([first]) => { if (!mountainId.value && first) mountainId.value = first.mountainId; }, { immediate: true });
watch(courses, ([first]) => { courseId.value = first?.courseId ?? 0; }, { immediate: true });

const startAt = computed(() => toStartAt(date.value, hour.value));
const isPastHour = (value: number) => new Date(toStartAt(date.value, value)) <= new Date();
const buttonState = computed(() => {
  if (props.candidates.length >= props.max) return { label: `후보는 ${props.max}개까지 넣을 수 있어요`, disabled: true };
  if (isPastHour(hour.value)) return { label: '이미 지난 시간이에요', disabled: true };
  const isDuplicated = props.candidates.some((item) => item.courseId === courseId.value && item.startAt === startAt.value);
  if (isDuplicated) return { label: '이미 넣은 후보예요', disabled: true };
  return { label: '후보에 추가', disabled: !course.value || props.isPending };
});

function nextSaturday() {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), now.getDate() + ((6 - now.getDay() + 7) % 7 || 7));
}

function add() {
  if (!mountain.value || !course.value) return;
  emit('add', {
    mountainName: mountain.value.mountainName,
    mountainImageUrl: mountain.value.mountainImageUrl,
    courseId: course.value.courseId,
    courseName: course.value.courseName,
    startAt: startAt.value,
  });
}
</script>

<template>
  <div class="picker">
    <section>
      <p class="tg-label">산</p>
      <p v-if="mountainsQuery.isError.value" class="tg-error">산 목록을 불러오지 못했어요.</p>
      <div class="scroll mountains">
        <button
          v-for="item in mountains"
          :key="item.mountainId"
          type="button"
          :aria-pressed="item.mountainId === mountainId"
          @click="mountainId = item.mountainId"
        >
          <img :src="item.mountainImageUrl" alt="" loading="lazy" />{{ item.mountainName }}
        </button>
      </div>
    </section>
    <section>
      <p class="tg-label">코스</p>
      <p v-if="coursesQuery.isError.value" class="tg-error">코스를 불러오지 못했어요.</p>
      <div class="scroll chips">
        <button
          v-for="item in courses"
          :key="item.courseId"
          type="button"
          :aria-pressed="item.courseId === courseId"
          @click="courseId = item.courseId"
        >{{ item.courseName }}</button>
      </div>
    </section>
    <div class="when">
      <section><DatePicker v-model="date" :is-wide="isWide" /></section>
      <section>
        <p class="tg-label">출발 시간</p>
        <div class="scroll chips hours">
          <button
            v-for="value in HOURS"
            :key="value"
            type="button"
            :aria-pressed="value === hour"
            :disabled="isPastHour(value)"
            @click="hour = value"
          >{{ String(value).padStart(2, '0') }}:00</button>
        </div>
      </section>
    </div>
    <p v-if="errorMessage" class="tg-error" role="alert">{{ errorMessage }}</p>
    <button type="button" class="tg-button add" :class="{ quiet: isWide }" :disabled="buttonState.disabled" @click="add">
      {{ buttonState.label }}
    </button>
  </div>
</template>

<style scoped>
.picker {
  display: grid;
  gap: 1.1rem;
  margin-top: 1.1rem;
}

.picker > *,
.when > * {
  min-width: 0;
}

section > .tg-label {
  margin-bottom: 0.55rem;
}

.scroll {
  display: flex;
  gap: 0.5rem;
  overflow-x: auto;
  margin: 0 -1.25rem;
  padding: 0 1.25rem;
  scrollbar-width: none;
}

.scroll button {
  flex: none;
  border: 0;
  color: var(--grey-100);
  cursor: pointer;
}

.scroll button:focus-visible {
  outline: 2px solid var(--grey-100);
  outline-offset: -2px;
}

.mountains {
  gap: 0.6rem;
}

.mountains button {
  width: 5.25rem;
  padding: 0;
  background: none;
  color: var(--grey-70);
  font-size: 0.8125rem;
}

.mountains img {
  display: block;
  box-sizing: border-box;
  width: 100%;
  height: 4.1rem;
  margin-bottom: 0.4rem;
  border: 2px solid transparent;
  border-radius: 0.75rem;
  object-fit: cover;
  opacity: 0.6;
}

.mountains button[aria-pressed='true'] {
  color: var(--grey-100);
  font-weight: 700;
}

.mountains button[aria-pressed='true'] img {
  border-color: var(--primary-normal);
  opacity: 1;
}

.chips {
  min-height: 2.4rem;
}

.chips button {
  height: 2.4rem;
  padding: 0 0.9rem;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.09);
  font-size: 0.875rem;
  font-weight: 500;
}

.chips button[aria-pressed='true'] {
  background: var(--primary-normal);
  color: var(--grey-0);
  font-weight: 700;
}

.chips button:disabled {
  background: rgba(255, 255, 255, 0.05);
  color: var(--grey-40);
  cursor: default;
}

.when {
  display: grid;
  gap: 1.1rem;
}

.add {
  margin-top: 0.4rem;
}

@media (min-width: 900px) {
  .picker {
    gap: 0.7rem;
    margin-top: 0.7rem;
  }

  section > .tg-label {
    margin-bottom: 0.4rem;
  }

  .scroll {
    margin: 0;
    padding: 0 0 0.35rem;
    scrollbar-color: var(--grey-40) transparent;
    scrollbar-width: thin;
  }

  .mountains button {
    width: 6rem;
  }

  .mountains img {
    height: 4.1rem;
  }

  .when {
    grid-template-columns: minmax(0, 1fr) 10.6rem;
    gap: 2rem;
  }

  .hours {
    display: grid;
    grid-template-columns: 1fr 1fr;
    align-content: start;
    overflow: visible;
  }

  .hours {
    gap: 0.4rem 0.5rem;
  }

  .hours button {
    height: 2.15rem;
    border-radius: 0.75rem;
  }

  .add {
    min-height: 3rem;
    margin-top: 0;
  }
}
</style>
