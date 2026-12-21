<script setup lang="ts">
import { computed } from 'vue';
import WarningBadge from '../components/WarningBadge.vue';
import { useCurrentWarnings } from '../composables/useWarnings';
import { checkedAtLabel, effectiveLabel, groupWarnings, releaseLabel } from '../utils/warnings';

const query = useCurrentWarnings();
const data = computed(() => query.data.value);
const unavailable = computed(() => query.isError.value || data.value?.available === false);

const sections = computed(() => [
  {
    title: '산에 내려진 특보',
    empty: '지금 산에 내려진 특보가 없습니다.',
    rows: (data.value?.mountains ?? []).flatMap((mountain) =>
      groupWarnings(mountain.warnings).map((group) => ({ mountainName: mountain.mountainName, group }))),
  },
  {
    title: '그 밖의 지역',
    empty: '그 밖의 지역에 내려진 특보가 없습니다.',
    rows: groupWarnings(data.value?.otherRegions ?? []).map((group) => ({ mountainName: '', group })),
  },
]);
</script>

<template>
  <main class="page">
    <h1>기상 특보</h1>
    <p class="caption">
      기상청 발표<template v-if="data?.checkedAt"> · {{ checkedAtLabel(data.checkedAt) }}</template>
    </p>
    <p v-if="unavailable" class="message" role="status">
      지금은 특보 정보를 확인할 수 없습니다. 기상청에서 직접 확인해 주세요.
    </p>
    <p v-else-if="!data" class="message">특보 정보를 불러오는 중입니다.</p>
    <template v-else>
      <section v-for="section in sections" :key="section.title">
        <h2>{{ section.title }} <small>{{ section.rows.length }}건</small></h2>
        <p v-if="!section.rows.length" class="message">{{ section.empty }}</p>
        <article v-for="{ mountainName, group } in section.rows" :key="`${mountainName}|${group.title}|${group.effectiveFrom}|${group.regionNames[0]}`">
          <WarningBadge :warning="group" />
          <div class="area">
            <strong v-if="mountainName">{{ mountainName }}</strong>
            <span>{{ group.regionNames.join(' · ') }}</span>
          </div>
          <div class="time">
            <span>{{ effectiveLabel(group) }}</span>
            <span>{{ releaseLabel(group) }}</span>
          </div>
        </article>
      </section>
    </template>
  </main>
</template>

<style scoped>
.page {
  box-sizing: border-box;
  min-height: calc(100dvh - 5rem);
  padding: 1.5rem max(1rem, calc(50vw - 30rem)) 2rem;
  background: var(--grey-0);
  color: var(--grey-100);
  word-break: keep-all;
}

h1 {
  font-size: 1.6rem;
  font-weight: 700;
}

.caption {
  margin-top: 0.35rem;
  color: var(--grey-70);
  font-size: 0.85rem;
}

h2 {
  margin: 1.6rem 0 0.6rem;
  font-size: 1.05rem;
  font-weight: 700;
}

small {
  color: var(--grey-70);
  font-size: 0.85rem;
  font-weight: 400;
}

.message {
  padding: 0.9rem 1rem;
  border-radius: 0.5rem;
  background: var(--grey-10);
  color: var(--grey-80);
  font-size: 0.9rem;
}

.caption + .message {
  margin-top: 1.2rem;
}

article {
  display: grid;
  grid-template-columns: 8rem minmax(0, 1fr) minmax(10rem, auto);
  gap: 0.5rem 1rem;
  align-items: center;
  margin-bottom: 0.5rem;
  padding: 0.9rem 1rem;
  border-radius: 0.5rem;
  background: var(--grey-10);
}

article > b {
  justify-self: start;
}

.area strong {
  display: block;
  margin-bottom: 0.15rem;
  font-size: 1.05rem;
  font-weight: 700;
}

.area span,
.time span {
  color: var(--grey-80);
  font-size: 0.85rem;
  line-height: 1.45;
}

.time span {
  display: block;
}

@media (max-width: 760px) {
  article {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
