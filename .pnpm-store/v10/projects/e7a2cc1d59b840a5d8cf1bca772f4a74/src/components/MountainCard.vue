<script setup lang="ts">
import { computed } from 'vue';
import { css } from '@emotion/css';
import type { MountainData } from '../types/mountainTypes';

const props = defineProps<MountainData & { isDimmed?: boolean; isHovered?: boolean }>();

const cardClass = computed(() => css`
  flex: 0 0 22rem;
  height: 30rem;
  position: relative;
  overflow: hidden;
  border-radius: 0.5rem;
  border: 0;
  padding: 0;
  cursor: pointer;
  color: var(--grey-100);
  opacity: ${props.isDimmed ? 0.45 : 1};
  transform: ${props.isHovered ? 'translateY(-0.5rem)' : 'translateY(0)'};
  transition: transform 200ms ease, opacity 200ms ease;
  text-align: left;
`);

const imageClass = css`
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
`;

const contentClass = css`
  position: absolute;
  inset: auto 0 0;
  padding: 1.5rem;
  background: linear-gradient(to top, rgba(0, 0, 0, 0.82), rgba(0, 0, 0, 0));
`;
</script>

<template>
  <button :class="cardClass">
    <img :class="imageClass" :src="props.mountainImageUrl" :alt="props.mountainName" />
    <div :class="contentClass">
      <h3>{{ props.mountainName }}</h3>
      <p>{{ props.mountainDescription }}</p>
      <p>
        정상 {{ props.weatherMetric?.topTemperature }}° · 지표
        {{ props.weatherMetric?.surfaceTemperature }}°
      </p>
    </div>
  </button>
</template>

<style scoped>
h3 {
  margin: 0 0 0.75rem;
  font-size: var(--font-size-title);
  font-weight: var(--font-weight-bold);
}

p {
  margin: 0.25rem 0;
  font-size: var(--font-size-caption);
  line-height: 1.5;
}
</style>
