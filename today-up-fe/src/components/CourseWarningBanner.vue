<script setup lang="ts">
import { computed } from 'vue';
import type { CourseWarnings } from '../types/warningTypes';
import { checkedAtLabel, effectiveLabel, groupWarnings, isSevere, releaseLabel, type WarningGroup } from '../utils/warnings';
import WarningBadge from './WarningBadge.vue';

const props = defineProps<{ warnings?: CourseWarnings; isError: boolean }>();

const unavailable = computed(() => props.isError || props.warnings?.available === false);
const duringHike = computed(() => groupWarnings(props.warnings?.duringHike ?? []));
const releasedBeforeStart = computed(() => groupWarnings(props.warnings?.releasedBeforeStart ?? []));

function overlapLabel(group: WarningGroup) {
  return group.level === 'PRELIMINARY' ? '산행 시간과 겹칠 수 있습니다' : '산행 시간과 겹칩니다';
}

function detail(group: WarningGroup) {
  const areas = group.areas.map((area) => area.name).join(', ');
  return `${areas} ${[effectiveLabel(group), releaseLabel(group)].filter(Boolean).join(', ')}`;
}
</script>

<template>
  <div v-if="unavailable" class="banner unknown" role="status">
    <span>
      지금은 특보 정보를 확인할 수 없습니다. 출발 전에 기상청에서 확인해 주세요.
      <template v-if="props.warnings?.checkedAt">(마지막 {{ checkedAtLabel(props.warnings.checkedAt) }})</template>
    </span>
  </div>
  <template v-else>
    <div v-if="duringHike.length" class="banner" :class="{ severe: duringHike.some(isSevere) }" role="alert">
      <p v-for="group in duringHike" :key="detail(group) + group.title">
        <WarningBadge :warning="group" />
        <strong>{{ overlapLabel(group) }}</strong>
        <span>{{ detail(group) }}</span>
      </p>
    </div>
    <div v-if="releasedBeforeStart.length" class="banner released" role="status">
      <p v-for="group in releasedBeforeStart" :key="detail(group) + group.title">
        <WarningBadge :warning="group" />
        <strong>지금 발효 중, 출발 전 해제 예고</strong>
        <span>{{ detail(group) }}</span>
      </p>
    </div>
  </template>
</template>

<style scoped>
.banner {
  display: grid;
  gap: 0.5rem;
  padding: 0.6rem 0.85rem;
  border: 1px solid #ffb74d;
  border-radius: 0.5rem;
  background: rgba(74, 45, 6, 0.88);
  color: var(--grey-100);
  font-size: 0.84rem;
  line-height: 1.4;
  word-break: keep-all;
}

.severe {
  border-color: #e5484d;
  background: rgba(86, 16, 20, 0.92);
}

.released,
.unknown {
  border-color: var(--grey-50);
  background: rgba(20, 20, 20, 0.72);
}

p {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.35rem 0.75rem;
  margin: 0;
}

strong {
  color: #ffd699;
  font-weight: 700;
}

.severe strong {
  color: #ffc9cb;
}

.released strong {
  color: var(--grey-90);
}

span {
  color: var(--grey-90);
}
</style>
