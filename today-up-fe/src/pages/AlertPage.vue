<script setup lang="ts">
import { computed, ref } from 'vue';
import WarningBadge from '../components/WarningBadge.vue';
import WarningMap from '../components/WarningMap.vue';
import { useCurrentWarnings } from '../composables/useWarnings';
import type { MountainWarnings, Warning } from '../types/warningTypes';
import { groupByProvince } from '../utils/warningAreas';
import {
  checkedAtLabel, effectiveLabel, groupWarnings, releaseLabel, type WarningGroup,
} from '../utils/warnings';

interface Row {
  key: string;
  warning: WarningGroup;
  mountain?: MountainWarnings;
}

// 지역이 이보다 많으면 시도별 개수만 적고, 카드를 눌렀을 때 이름을 모두 보여 준다.
const MAX_AREAS_WITHOUT_SUMMARY = 6;

const query = useCurrentWarnings();
const data = computed(() => query.data.value);
const unavailable = computed(() => query.isError.value || data.value?.available === false);

const allWarnings = computed(() => [
  ...(data.value?.mountains ?? []).flatMap((mountain) => mountain.warnings),
  ...(data.value?.otherRegions ?? []),
]);

const sections = computed(() => [
  {
    title: '산에 내려진 특보',
    empty: '지금 산에 내려진 특보가 없습니다.',
    rows: (data.value?.mountains ?? []).flatMap((mountain) => toRows(mountain.warnings, mountain)),
  },
  {
    title: '그 밖의 지역',
    empty: '그 밖의 지역에 내려진 특보가 없습니다.',
    rows: toRows(data.value?.otherRegions ?? []),
  },
]);
const rows = computed(() => sections.value.flatMap((section) => section.rows));

// 5분마다 목록을 새로 받는다. 고른 특보가 그사이 해제되면 전국 지도로 돌아간다.
const selectedKey = ref<string | null>(null);
const selected = computed(() => rows.value.find((row) => row.key === selectedKey.value) ?? null);

function toRows(warnings: Warning[], mountain?: MountainWarnings): Row[] {
  return groupWarnings(warnings, allWarnings.value).map((warning) => ({
    key: [mountain?.mountainId, warning.title, warning.effectiveFrom, warning.regionId].join('|'),
    warning,
    mountain,
  }));
}

function toggle(key: string) {
  selectedKey.value = selectedKey.value === key ? null : key;
}
</script>

<template>
  <main class="page" :class="{ 'with-map': !unavailable && rows.length }">
    <div class="title">
      <h1>기상 특보</h1>
      <p class="caption">
        기상청 발표<template v-if="data?.checkedAt"> · {{ checkedAtLabel(data.checkedAt) }}</template>
      </p>
    </div>
    <WarningMap
      v-if="!unavailable && rows.length"
      class="map"
      :warnings="rows.map((row) => row.warning)"
      :mountains="data?.mountainLocations ?? []"
      :warned-mountain-ids="data?.mountains.map((mountain) => mountain.mountainId) ?? []"
      :selected="selected && { warning: selected.warning, mountainId: selected.mountain?.mountainId }"
      @show-all="selectedKey = null"
    />
    <p v-if="unavailable" class="message" role="status">
      지금은 특보 정보를 확인할 수 없습니다. 기상청에서 직접 확인해 주세요.
    </p>
    <p v-else-if="!data" class="message">특보 정보를 불러오는 중입니다.</p>
    <div v-else class="list">
      <section v-for="section in sections" :key="section.title">
        <h2>{{ section.title }} <small>{{ section.rows.length }}건</small></h2>
        <p v-if="!section.rows.length" class="message">{{ section.empty }}</p>
        <button
          v-for="{ key, warning, mountain } in section.rows"
          :key="key"
          type="button"
          class="card"
          :aria-pressed="key === selected?.key"
          @click="toggle(key)"
        >
          <span class="top">
            <WarningBadge :warning="warning" />
            <span class="time">
              <span>{{ effectiveLabel(warning) }}</span>
              <span v-if="releaseLabel(warning)">{{ releaseLabel(warning) }}</span>
            </span>
          </span>
          <strong v-if="mountain">{{ mountain.mountainName }}</strong>
          <span v-if="warning.areas.length <= MAX_AREAS_WITHOUT_SUMMARY" class="area">
            {{ warning.areas.map((area) => area.name).join(' · ') }}
          </span>
          <template v-else-if="key === selected?.key">
            <span class="provinces">
              <template v-for="{ province, names } in groupByProvince(warning.areas)" :key="province">
                <b>{{ province }}</b>
                <span>{{ names.join(' · ') }}</span>
              </template>
            </span>
            <span class="more">접기 ▴</span>
          </template>
          <span v-else class="summary">
            <span class="counts">
              <span v-for="{ province, names } in groupByProvince(warning.areas)" :key="province">
                <b>{{ province }}</b> {{ names.length }}곳
              </span>
            </span>
            <span class="more">펼치기 ▾</span>
          </span>
        </button>
      </section>
    </div>
  </main>
</template>

<style scoped>
.page {
  --map-height: min(20rem, 38dvh);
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
  border-radius: 0.75rem;
  background: var(--grey-10);
  color: var(--grey-80);
  font-size: 0.9rem;
}

.title + .message {
  margin-top: 1.2rem;
}

/* 카드를 내려 보면서 눌러도 지도가 보이게 머리글 아래에 붙여 둔다. */
.map {
  position: sticky;
  z-index: 1;
  top: 5rem;
  margin: 0 -1rem;
  padding: 1rem 1rem 0.6rem;
  background: var(--grey-0);
}

.card {
  display: block;
  box-sizing: border-box;
  width: 100%;
  margin-bottom: 0.5rem;
  padding: 0.9rem 1rem;
  border: 2px solid transparent;
  border-radius: 0.75rem;
  background: var(--grey-10);
  color: inherit;
  font: inherit;
  text-align: left;
  word-break: inherit;
  cursor: pointer;
}

.card[aria-pressed='true'] {
  border-color: var(--primary-normal);
}

.top {
  display: flex;
  gap: 0.75rem;
  align-items: center;
  justify-content: space-between;
}

.time {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.time span + span::before {
  margin: 0 0.3rem;
  content: '·';
}

.time,
.area {
  color: var(--grey-80);
  font-size: 0.85rem;
  line-height: 1.5;
}

.card strong {
  display: block;
  margin-top: 0.6rem;
  font-size: 1.05rem;
  font-weight: 700;
}

.area {
  display: block;
  margin-top: 0.2rem;
}

.top + .area {
  margin-top: 0.6rem;
}

.summary {
  display: flex;
  gap: 0.75rem;
  align-items: flex-end;
  justify-content: space-between;
  margin-top: 0.7rem;
}

.counts {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem 1rem;
  color: var(--grey-80);
  font-size: 0.92rem;
}

.provinces {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 0.55rem 0.9rem;
  margin-top: 0.8rem;
  color: var(--grey-80);
  font-size: 0.88rem;
  line-height: 1.5;
}

.card b {
  color: var(--grey-100);
  font-weight: 700;
}

.more {
  flex: none;
  color: var(--grey-70);
  font-size: 0.8rem;
}

.provinces + .more {
  display: block;
  margin-top: 0.5rem;
  text-align: right;
}

/* 가로로 든 휴대폰처럼 낮은 화면에서는 지도가 목록을 다 가리므로 붙여 두지 않는다. */
@media (max-height: 540px) {
  .page {
    --map-height: 16rem;
  }

  .map {
    position: static;
  }
}

@media (min-width: 900px) {
  .page.with-map {
    --map-height: min(38rem, calc(100dvh - 9.5rem));
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 34rem);
    grid-template-rows: auto 1fr;
    gap: 0 2.5rem;
    padding-inline: max(2rem, calc(50vw - 34rem));
  }

  .map {
    position: sticky;
    top: 5.5rem;
    grid-row: 1 / 3;
    grid-column: 2;
    align-self: start;
    margin: 0;
    padding: 0;
  }

  .title,
  .list {
    grid-column: 1;
  }
}
</style>
