<script setup lang="ts">
import { computed } from 'vue';
import { css } from '@emotion/css';
import type { MountainData } from '../types/mountainTypes';
import { precipitationLabel, precipitationProbabilityLabel } from '../utils/precipitation';

const props = defineProps<MountainData & { isDimmed?: boolean; isHovered?: boolean }>();

const NO_DATA = '정보 없음';
const skyLabels: Record<string, string> = { SUNNY: '맑음', CLOUDY: '구름 많음', OVERCAST: '흐림' };
const forecastLabel = computed(() => {
  const metric = props.weatherMetric;
  if (!metric) return `날씨 ${NO_DATA}`;
  const date = new Date(metric.dateTime);
  return `${skyLabels[metric.sky] ?? metric.sky} · ${date.getMonth() + 1}월 ${date.getDate()}일 ${date.getHours()}시 예보`;
});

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
            {{ props.weatherMetric ? `기온 ${props.weatherMetric.temperature}° · 바람 ${props.weatherMetric.windSpeed}m/s` : `날씨 ${NO_DATA}` }}
          </p>
        </div>
      </div>
      <div :class="backClass">
        <div :class="backHeaderClass">
          <h3>{{ props.mountainName }}</h3>
          <p>{{ forecastLabel }}</p>
        </div>

        <div :class="weatherGridClass">
          <div :class="metricClass">
            <span>기온</span>
            <strong>{{ props.weatherMetric ? `${props.weatherMetric.temperature}°` : NO_DATA }}</strong>
          </div>
          <div :class="metricClass">
            <span>바람</span>
            <strong>{{ props.weatherMetric ? `${props.weatherMetric.windSpeed}m/s` : NO_DATA }}</strong>
          </div>
          <div :class="metricClass">
            <span>{{ props.weatherMetric ? precipitationProbabilityLabel(props.weatherMetric) : '강수' }}</span>
            <strong>{{ props.weatherMetric ? precipitationLabel(props.weatherMetric) : NO_DATA }}</strong>
          </div>
          <div :class="metricClass">
            <span>습도</span>
            <strong>{{ props.weatherMetric ? `${props.weatherMetric.humidity}%` : NO_DATA }}</strong>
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
