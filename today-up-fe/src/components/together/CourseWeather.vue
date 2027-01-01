<script setup lang="ts">
import { computed } from 'vue';
import type { CourseForecast } from '../../composables/useCourseForecast';
import { hasForecast, midtermRegionLabel, midtermSummary, noForecastLabel, skyLabels, timeLabel } from '../../utils/hiking';
import WeatherIcon from './WeatherIcon.vue';

const props = defineProps<{ forecast: CourseForecast }>();

const stops = computed(() => {
  const { startCard, arrivalCard, descentCard, startDateTime, arrivalDateTime, descentDateTime } = props.forecast;
  return [
    { name: '시작', time: startDateTime, card: startCard },
    { name: '정상', time: arrivalDateTime, card: arrivalCard },
    { name: '하산', time: descentDateTime, card: descentCard },
  ].map(({ name, time, card }) => ({
    name,
    time: timeLabel(time),
    temperature: card ? `${card.temperature}°` : '-',
    detail: card ? `${weatherLabel(card)}, ${card.windSpeed}m/s` : '정보 없음',
  }));
});

const midterm = computed(() => props.forecast.midtermForecast ?? null);
const midtermLine = computed(() => (midterm.value ? midtermSummary(midterm.value) : null));

function weatherLabel(card: { precipitationType: string; precipitationTypeDescription?: string; sky: string }) {
  if (card.precipitationType !== 'NONE' && card.precipitationTypeDescription) return card.precipitationTypeDescription;
  return skyLabels[card.sky] ?? card.sky;
}
</script>

<template>
  <section>
    <p class="altitude">정상 {{ Math.round(forecast.courseAltitude).toLocaleString() }}m</p>
    <!-- 어느 산이든 같은 그림이다. 실제 높이나 기온을 나타내지 않는다. -->
    <svg viewBox="0 -15 372 107" aria-hidden="true">
      <path d="M0 92V74L28 62 52 68 86 44 104 52 134 26 150 34 186 6 214 30 232 24 262 50 284 42 318 66 342 60 372 76V92Z" fill="rgba(255,255,255,.10)" />
      <path d="M0 92V84L62 80 100 62 128 58 158 30 186 6 210 34 240 48 268 66 310 80 372 85V92Z" fill="rgba(255,255,255,.16)" />
      <path d="M186 6V-12" stroke="#fff" stroke-width="2" stroke-linecap="round" />
      <path d="M187-12 201-7 187-2Z" fill="#fff35b" />
      <path d="M62 80 100 62 128 58 158 30 186 6 210 34 240 48 268 66 310 80" fill="none" stroke="#fff35b" stroke-width="2.5" stroke-dasharray="1 6" stroke-linecap="round" />
      <circle cx="62" cy="80" r="5" fill="#fff35b" />
      <circle cx="310" cy="80" r="5" fill="#fff35b" />
    </svg>
    <dl v-if="hasForecast(forecast)">
      <div v-for="stop in stops" :key="stop.name">
        <dt>{{ stop.name }}</dt>
        <dd>{{ stop.time }}</dd>
        <dd class="temperature">{{ stop.temperature }}</dd>
        <dd>{{ stop.detail }}</dd>
      </div>
    </dl>
    <div v-else class="empty">
      <strong v-if="midtermLine"><WeatherIcon :name="midtermLine.iconName" />{{ midtermLine.label }}</strong>
      <strong v-else>{{ noForecastLabel(forecast.startDateTime) }}</strong>
      <p>
        <template v-if="midterm">{{ midtermRegionLabel(midterm) }}<br /></template>
        정상 기온과 준비물은 산행 3일 전쯤부터 보여요.
      </p>
    </div>
  </section>
</template>

<style scoped>
section {
  padding: 1rem 0 1.15rem;
  border-radius: 1.15rem;
  background: rgba(255, 255, 255, 0.075);
}

.altitude {
  font-size: 0.8125rem;
  font-weight: 700;
  text-align: center;
}

section > svg {
  display: block;
  width: 100%;
  height: auto;
}

dl {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin: 0;
  padding-top: 0.85rem;
  text-align: center;
}

dt {
  margin-bottom: 0.25rem;
  font-size: 0.90625rem;
  font-weight: 700;
}

dd {
  margin: 0;
  color: var(--grey-70);
  font-size: 0.8125rem;
  line-height: 1.5;
  word-break: keep-all;
}

dd.temperature {
  color: var(--grey-100);
  font-size: 1.4375rem;
  font-weight: 700;
  line-height: 1.45;
}

.empty {
  padding: 1.25rem 1rem 0.5rem;
  text-align: center;
}

.empty strong {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  font-size: 1.05rem;
  font-weight: 700;
}

.empty p {
  margin-top: 0.4rem;
  color: var(--grey-70);
  font-size: 0.875rem;
  word-break: keep-all;
}
</style>
