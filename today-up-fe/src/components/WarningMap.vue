<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useTemplateRef } from 'vue';
import useWarningRegions from '../composables/useWarningRegions';
import type { MapBox, MountainLocation, Warning } from '../types/warningTypes';
import { fitView, LabelPlacer, MINOR_FONT_SIZE, severity, toScreenBox, unionBox } from '../utils/warningMap';
import type { WarningGroup } from '../utils/warnings';

const props = defineProps<{
  warnings: WarningGroup[];
  mountains: MountainLocation[];
  warnedMountainIds: number[];
  // 고른 특보. 없으면 전국을 보여 준다.
  selected: { warning: WarningGroup; mountainId?: number } | null;
}>();
defineEmits<{ showAll: [] }>();

const BUTTON_BOX: MapBox = [0, 0, 104, 54];
// 화면에서 이보다 작은 구역은 칠해도 보이지 않아 점으로 표시한다(px).
const MIN_VISIBLE_SIZE = 7;

const query = useWarningRegions();
const data = computed(() => query.data.value);
const frame = useTemplateRef('frame');
const width = ref(0);
const height = ref(0);
const observer = new ResizeObserver(([entry]) => {
  width.value = entry.contentRect.width;
  height.value = entry.contentRect.height;
});
onMounted(() => observer.observe(frame.value!));
onBeforeUnmount(() => observer.disconnect());

const land = computed(() => Object.values(data.value?.regions ?? {}).map((region) => region.path).join(''));

const selectedIds = computed(() => new Set(props.selected?.warning.areas.flatMap((area) => area.regionIds)));
const missingNames = computed(() => {
  if (!data.value) return [];
  const { regions } = data.value;
  const shown = props.selected ? [props.selected.warning] : props.warnings;
  return [...new Set(shown.flatMap((warning) =>
    warning.areas.filter((area) => area.regionIds.some((id) => !regions[id])).map((area) => area.name)))];
});

const view = computed(() => {
  if (!data.value || !width.value || !height.value) return null;
  const { regions } = data.value;
  const boxes = [...selectedIds.value].filter((id) => regions[id]).map((id) => regions[id].box);
  return boxes.length
    ? fitView(unionBox(boxes), width.value, height.value, 0.13)
    : fitView(unionBox(Object.values(regions).map((region) => region.box)), width.value, height.value, 0.02);
});

// 한 구역에 특보가 여럿이면 가장 심한 것으로 칠한다. 고른 특보의 구역은 그 특보로 칠한다.
const areas = computed(() => {
  if (!data.value || !view.value) return [];
  const levels = new Map<string, Warning['level']>();
  for (const warning of props.warnings) {
    for (const id of warning.areas.flatMap((area) => area.regionIds)) {
      const level = levels.get(id);
      if (!level || severity(warning.level) > severity(level)) levels.set(id, warning.level);
    }
  }
  return [...levels]
    .filter(([id]) => data.value!.regions[id])
    .map(([id, level]) => {
      const region = data.value!.regions[id];
      const isSelected = selectedIds.value.has(id);
      const [left, top, right, bottom] = toScreenBox(region.mainBox, view.value!);
      return {
        id,
        path: region.path,
        level: isSelected ? props.selected!.warning.level : level,
        isSelected,
        isDimmed: !!props.selected && !isSelected,
        dot: Math.max(right - left, bottom - top) < MIN_VISIBLE_SIZE
          ? { x: (left + right) / 2, y: (top + bottom) / 2 }
          : null,
      };
    })
    // 뒤에 그린 것이 위로 온다. 고른 것, 심한 것이 가려지지 않게 한다.
    .sort((a, b) => Number(b.isDimmed) - Number(a.isDimmed) || severity(a.level) - severity(b.level));
});

// 산은 모두 표시하고, 특보가 있는 산(특보를 골랐으면 그 산)만 눈에 띄게 한다.
const peaks = computed(() => {
  if (!data.value || !view.value) return [];
  const { west, north, xScale, yScale } = data.value.projection;
  const { scale, x, y } = view.value;
  const activeIds = props.selected ? [props.selected.mountainId] : props.warnedMountainIds;
  return props.mountains
    .map((mountain) => ({
      name: mountain.mountainName,
      isActive: activeIds.includes(mountain.mountainId),
      x: (mountain.longitude - west) * xScale * scale + x,
      y: (north - mountain.latitude) * yScale * scale + y,
    }))
    .sort((a, b) => Number(a.isActive) - Number(b.isActive));
});

const labels = computed(() => {
  if (!data.value || !view.value) return [];
  const { regions } = data.value;
  const taken = peaks.value.map(({ x, y, isActive }): MapBox => (
    isActive ? [x - 8, y - 8, x + 8, y + 7] : [x - 5, y - 5, x + 5, y + 4]));
  if (props.selected) taken.push(BUTTON_BOX);
  const placer = new LabelPlacer(width.value, height.value, taken);
  // 자리가 모자라면 뒤에 적는 이름이 빠진다. 특보가 있는 산, 구역, 나머지 산 순서로 적는다.
  const placePeaks = (isActive: boolean) => peaks.value
    .filter((peak) => peak.isActive === isActive)
    .map((peak) => ({
      label: isActive
        ? placer.placeBeside(peak.name, peak.x, peak.y, 9)
        : placer.placeBeside(peak.name, peak.x, peak.y, 6, MINOR_FONT_SIZE),
      isMinor: !isActive,
    }));
  const names = placePeaks(true);
  if (props.selected) {
    const { scale, x, y } = view.value;
    names.push(...placer.placeRegions(props.selected.warning.areas.flatMap(({ name, regionIds }) => {
      const region = regions[regionIds[0]];
      return region ? [{
        name,
        box: toScreenBox(region.mainBox, view.value!),
        x: region.label[0] * scale + x,
        y: region.label[1] * scale + y,
      }] : [];
    })).map((label) => ({ label, isMinor: false })));
  }
  names.push(...placePeaks(false));
  return names.flatMap(({ label, isMinor }) => (label ? [{ ...label, isMinor }] : []));
});

const description = computed(() => (props.selected
  ? `${props.selected.warning.title} 지역: ${props.selected.warning.areas.map((area) => area.name).join(', ')}`
  : '특보가 내려진 지역을 칠한 전국 지도'));
</script>

<template>
  <!-- 경계를 받지 못해도 목록으로 모두 볼 수 있어, 지도 자리만 없앤다. -->
  <figure v-if="!query.isError.value">
    <div ref="frame" class="frame">
      <svg v-if="data && view" :viewBox="`0 0 ${width} ${height}`" role="img" :aria-label="description">
        <g class="land" :style="{ transform: `translate(${view.x}px, ${view.y}px) scale(${view.scale})` }">
          <path class="ground" :d="land" />
          <path
            v-for="area in areas"
            :key="area.id"
            :d="area.path"
            class="area"
            :class="[area.level, { selected: area.isSelected, dimmed: area.isDimmed }]"
          />
          <path class="province" :d="data.provinceLines" />
        </g>
        <g :key="`${view.scale}|${view.x}|${view.y}`" class="marks">
          <template v-for="area in areas" :key="area.id">
            <circle
              v-if="area.dot"
              :cx="area.dot.x"
              :cy="area.dot.y"
              r="3.5"
              class="area"
              :class="[area.level, { selected: area.isSelected, dimmed: area.isDimmed }]"
            />
          </template>
          <path
            v-for="peak in peaks"
            :key="peak.name"
            class="peak"
            :class="{ minor: !peak.isActive }"
            :d="`M${peak.x} ${peak.y}${peak.isActive ? 'm0-7l7 12h-14z' : 'm0-4.5l4.5 8h-9z'}`"
          />
          <text v-for="label in labels" :key="label.text" :class="{ minor: label.isMinor }" :x="label.x" :y="label.y">
            {{ label.text }}
          </text>
        </g>
      </svg>
      <button v-if="selected" type="button" @click="$emit('showAll')">전체 보기</button>
    </div>
    <figcaption>
      <p v-if="missingNames.length" class="missing">지도에 표시하지 못한 지역: {{ missingNames.join(' · ') }}</p>
      경계 자료: 통계청 SGIS,
      <a href="https://github.com/vuski/admdongkor" target="_blank" rel="noopener">vuski/admdongkor</a>
      (<a href="https://creativecommons.org/licenses/by/4.0/deed.ko" target="_blank" rel="noopener">CC BY 4.0</a>)를 가공
    </figcaption>
  </figure>
</template>

<style scoped>
.frame {
  position: relative;
  height: var(--map-height);
  overflow: hidden;
  border-radius: 1rem;
  background: #0e0e0e;
}

svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.land {
  transition: transform 0.35s ease;
}

path {
  fill-rule: evenodd;
  stroke-linejoin: round;
  vector-effect: non-scaling-stroke;
}

.ground {
  fill: #3a3a3a;
  stroke: #1c1c1c;
  stroke-width: 0.6;
}

.province {
  fill: none;
  stroke: #8a8a8a;
  pointer-events: none;
}

/* WarningBadge와 같은 색이다. */
.area {
  fill: #ffb74d;
  stroke: #5c3a08;
}

.PRELIMINARY {
  fill: #4a3310;
  stroke: #ffb74d;
}

.WARNING,
.SEVERE_WARNING {
  fill: #c62a2f;
  stroke: #ff9a9d;
}

.selected.PRELIMINARY {
  fill: #7d5616;
  stroke-width: 2;
}

.dimmed {
  opacity: 0.4;
}

.dimmed.PRELIMINARY {
  fill: none;
}

.marks {
  animation: appear 0.2s ease 0.25s backwards;
}

.peak {
  fill: #fff;
  stroke: #000;
  stroke-width: 1.5;
}

.peak.minor {
  fill: #a8a8a8;
  stroke-width: 1;
}

text {
  fill: #fff;
  stroke: #000;
  stroke-width: 3.5px;
  paint-order: stroke;
  font-size: 13px;
  font-weight: 700;
  text-anchor: middle;
  dominant-baseline: central;
}

text.minor {
  fill: #b8b8b8;
  stroke-width: 3px;
  font-size: 11px;
  font-weight: 500;
}

button {
  position: absolute;
  top: 0.75rem;
  left: 0.75rem;
  padding: 0.5rem 0.85rem;
  border: 1px solid #555;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.8);
  color: #fff;
  font: inherit;
  font-size: 0.8rem;
  font-weight: 500;
  cursor: pointer;
}

figcaption {
  margin-top: 0.5rem;
  color: var(--grey-60);
  font-size: 0.7rem;
  line-height: 1.5;
}

.missing {
  color: var(--grey-80);
  font-size: 0.8rem;
}

a {
  color: inherit;
}

@keyframes appear {
  from {
    opacity: 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .land {
    transition: none;
  }

  .marks {
    animation: none;
  }
}
</style>
