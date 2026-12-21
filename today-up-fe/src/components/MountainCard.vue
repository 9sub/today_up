<script setup lang="ts">
import { computed } from 'vue';
import { css } from '@emotion/css';
import type { MountainData } from '../types/mountainTypes';
import type { Warning } from '../types/warningTypes';
import { precipitationLabel, precipitationProbabilityLabel } from '../utils/precipitation';
import { effectiveLabel, groupWarnings, releaseLabel } from '../utils/warnings';
import WarningBadge from './WarningBadge.vue';

const props = defineProps<MountainData & {
  isDimmed?: boolean;
  isHovered?: boolean;
  warnings: Warning[] | null;
  isWarningsLoading?: boolean;
}>();

const NO_DATA = '정보 없음';
const skyLabels: Record<string, string> = { SUNNY: '맑음', CLOUDY: '구름 많음', OVERCAST: '흐림' };
const forecastLabel = computed(() => {
  const metric = props.weatherMetric;
  if (!metric) return `날씨 ${NO_DATA}`;
  const date = new Date(metric.dateTime);
  return `${skyLabels[metric.sky] ?? metric.sky} · ${date.getMonth() + 1}월 ${date.getDate()}일 ${date.getHours()}시 예보`;
});

const warningGroups = computed(() => groupWarnings(props.warnings ?? []));
const firstWarning = computed(() => warningGroups.value[0]);
const otherWarningTitles = computed(() =>
  [...new Set(warningGroups.value.map((group) => group.title))].filter((title) => title !== firstWarning.value?.title));
const warningBox = computed(() => {
  if (props.isWarningsLoading) return { title: '특보 확인 중', text: '특보 정보를 불러오는 중입니다.' };
  if (!props.warnings) return { title: '특보 확인 불가', text: '지금은 특보 정보를 확인할 수 없습니다.' };
  const first = firstWarning.value;
  if (!first) return { title: '특보 없음', text: '현재 이 산에 내려진 특보가 없습니다.' };
  const [region, ...others] = first.regionNames;
  const regions = others.length ? `${region} 외 ${others.length}곳` : region;
  return {
    title: [first.title, ...otherWarningTitles.value].join(' · '),
    text: `${regions} · ${releaseLabel(first) || effectiveLabel(first)}`,
  };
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

const badgeClass = css`
  position: absolute;
  top: 1rem;
  left: 1rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
  color: var(--grey-100);
  font-size: 0.82rem;
  font-weight: 700;
  text-shadow: 0 1px 3px #000;
`;

const alertClass = computed(() => css`
  min-height: 4.4rem;
  border-radius: 0.5rem;
  padding: 0.9rem;
  background: ${firstWarning.value ? '#fff3cd' : 'var(--grey-98)'};
  color: ${firstWarning.value ? '#533f03' : 'var(--grey-50)'};
  box-sizing: border-box;

  strong {
    display: block;
    margin-bottom: 0.28rem;
    color: ${firstWarning.value ? '#533f03' : 'var(--grey-20)'};
    font-weight: var(--font-weight-bold);
  }
`);
</script>

<template>
  <button :class="cardClass">
    <div :class="innerClass">
      <div :class="frontClass">
        <img :class="imageClass" :src="props.mountainImageUrl" :alt="props.mountainName" />
        <div v-if="firstWarning" :class="badgeClass">
          <WarningBadge :warning="firstWarning" />
          <span v-if="otherWarningTitles.length">외 {{ otherWarningTitles.length }}건</span>
        </div>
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
          <strong>{{ warningBox.title }}</strong>
          <p>{{ warningBox.text }}</p>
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
