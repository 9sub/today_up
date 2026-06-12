<script setup lang="ts">
import { css } from '@emotion/css';
import type { Option } from '../utils/utils';

const props = defineProps<{
  title: string;
  message?: string;
  mountainOptions: Option[];
  courseOptions: Option[];
  weekdayOptions?: Option[];
  selectedMountainId: number;
  selectedCourseId: number;
  selectedWeekdayId?: number;
  submitLabel?: string;
}>();

const emit = defineEmits<{
  mountainChange: [value: number];
  courseChange: [value: number];
  weekdayChange: [value: number];
  submit: [];
}>();

const wrapperClass = css`
  width: min(64rem, calc(100vw - 2rem));
  padding: 2rem;
  border-radius: 0.5rem;
  box-sizing: border-box;
  background: rgba(0, 0, 0, 0.52);
  backdrop-filter: blur(0.5rem);
  color: var(--grey-100);
`;

const titleClass = css`
  margin: 0 0 0.5rem;
  font-size: var(--font-size-title);
  font-weight: var(--font-weight-bold);
`;

const formClass = css`
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.75rem;
  margin-top: 1.5rem;

  @media (max-width: 768px) {
    grid-template-columns: 1fr;
  }
`;

const fieldClass = css`
  min-width: 0;
  height: 3.5rem;
  padding: 0 1rem;
  border: 0;
  border-radius: 0.5rem;
  background: var(--grey-100);
  color: var(--grey-10);
`;

const buttonClass = css`
  height: 3.5rem;
  border: 0;
  border-radius: 0.5rem;
  background: var(--primary-normal);
  color: var(--grey-0);
  font-weight: var(--font-weight-bold);
  cursor: pointer;
`;
</script>

<template>
  <section :class="wrapperClass">
    <h2 :class="titleClass">{{ props.title }}</h2>
    <p v-if="props.message">{{ props.message }}</p>
    <form :class="formClass" @submit.prevent="emit('submit')">
      <select
        :class="fieldClass"
        :value="props.selectedMountainId"
        @change="emit('mountainChange', Number(($event.target as HTMLSelectElement).value))"
      >
        <option :value="0">산 선택</option>
        <option v-for="option in props.mountainOptions" :key="option.id" :value="option.id">
          {{ option.name }}
        </option>
      </select>
      <select
        :class="fieldClass"
        :value="props.selectedCourseId"
        @change="emit('courseChange', Number(($event.target as HTMLSelectElement).value))"
      >
        <option :value="0">코스 선택</option>
        <option v-for="option in props.courseOptions" :key="option.id" :value="option.id">
          {{ option.name }}
        </option>
      </select>
      <select
        v-if="props.weekdayOptions"
        :class="fieldClass"
        :value="props.selectedWeekdayId ?? 1"
        @change="emit('weekdayChange', Number(($event.target as HTMLSelectElement).value))"
      >
        <option v-for="option in props.weekdayOptions" :key="option.id" :value="option.id">
          {{ option.name }}
        </option>
      </select>
      <button :class="buttonClass" type="submit">{{ props.submitLabel ?? '확인하기' }}</button>
    </form>
  </section>
</template>
