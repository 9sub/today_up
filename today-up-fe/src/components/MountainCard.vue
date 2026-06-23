<script setup lang="ts">
import { computed } from 'vue';
import { css } from '@emotion/css';
import type { MountainData } from '../types/mountainTypes';

const props = defineProps<MountainData & { isDimmed?: boolean; isHovered?: boolean }>();

const cardClass = computed(() => css`
  flex: 0 0 22rem;
  height: 30rem;
  position: relative;
  perspective: 80rem;
  overflow: visible;
  background: transparent;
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

const innerClass = computed(() => css`
  position: relative;
  width: 100%;
  height: 100%;
  transform-style: preserve-3d;
  transition: transform 420ms ease;
  transform: ${props.isHovered ? 'rotateY(180deg)' : 'rotateY(0)'};
`);

const faceBaseClass = css`
  position: absolute;
  inset: 0;
  overflow: hidden;
  border-radius: 0.5rem;
  backface-visibility: hidden;
`;

const frontClass = css`
  ${faceBaseClass}
  color: var(--grey-100);
`;

const backClass = css`
  ${faceBaseClass}
  transform: rotateY(180deg);
  padding: 1.35rem;
  box-sizing: border-box;
  background: var(--grey-100);
  color: var(--grey-0);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
`;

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

const backHeaderClass = css`
  h3 {
    margin: 0 0 0.35rem;
    color: var(--grey-0);
  }

  p {
    color: var(--grey-40);
  }
`;

const weatherGridClass = css`
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.7rem;
`;

const metricClass = css`
  min-height: 5.4rem;
  border-radius: 0.5rem;
  padding: 0.85rem;
  background: var(--grey-98);
  box-sizing: border-box;

  span {
    display: block;
    color: var(--grey-50);
    font-size: var(--font-size-caption);
  }

  strong {
    display: block;
    margin-top: 0.35rem;
    color: var(--grey-0);
    font-size: 1.5rem;
    font-weight: var(--font-weight-bold);
  }
`;

const alertClass = computed(() => css`
  min-height: 4.4rem;
  border-radius: 0.5rem;
  padding: 0.9rem;
  background: ${props.safetyAlert ? '#fff3cd' : 'var(--grey-98)'};
  color: ${props.safetyAlert ? '#533f03' : 'var(--grey-50)'};
  box-sizing: border-box;

  strong {
    display: block;
    margin-bottom: 0.28rem;
    color: ${props.safetyAlert ? '#533f03' : 'var(--grey-20)'};
    font-weight: var(--font-weight-bold);
  }
`);
</script>

<template>
  <button :class="cardClass">
    <div :class="innerClass">
      <div :class="frontClass">
        <img :class="imageClass" :src="props.mountainImageUrl" :alt="props.mountainName" />
        <div :class="contentClass">
          <h3>{{ props.mountainName }}</h3>
          <p>{{ props.mountainDescription }}</p>
          <p>
            정상 {{ props.weatherMetric?.topTemperature }}° · 산 아래
            {{ props.weatherMetric?.surfaceTemperature }}°
          </p>
        </div>
      </div>
      <div :class="backClass">
        <div :class="backHeaderClass">
          <h3>{{ props.mountainName }}</h3>
          <p>{{ props.weatherMetric?.sky ?? '날씨' }} · 오늘 산행 요약</p>
        </div>

        <div :class="weatherGridClass">
          <div :class="metricClass">
            <span>정상 기온</span>
            <strong>{{ props.weatherMetric?.topTemperature ?? '-' }}°</strong>
          </div>
          <div :class="metricClass">
            <span>산 아래 기온</span>
            <strong>{{ props.weatherMetric?.surfaceTemperature ?? '-' }}°</strong>
          </div>
          <div :class="metricClass">
            <span>정상 풍속</span>
            <strong>{{ props.weatherMetric?.topWindSpeed ?? '-' }}m/s</strong>
          </div>
          <div :class="metricClass">
            <span>산 아래 풍속</span>
            <strong>{{ props.weatherMetric?.surfaceWindSpeed ?? '-' }}m/s</strong>
          </div>
        </div>

        <div :class="alertClass">
          <template v-if="props.safetyAlert">
            <strong>{{ props.safetyAlert.type }} {{ props.safetyAlert.level }}</strong>
            <p>{{ props.safetyAlert.message }}</p>
          </template>
          <template v-else>
            <strong>특보 없음</strong>
            <p>현재 등록된 안전 특보가 없습니다.</p>
          </template>
        </div>
      </div>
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
