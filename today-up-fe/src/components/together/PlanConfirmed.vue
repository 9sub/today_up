<script setup lang="ts">
import { computed, toRef } from 'vue';
import { useRouter } from 'vue-router';
import useCourseForecast from '../../composables/useCourseForecast';
import { useHikingPlanActions } from '../../composables/useHikingPlans';
import usePackingItems from '../../composables/usePackingItems';
import { useCourseWarnings } from '../../composables/useWarnings';
import type { HikingCandidate, HikingPlan } from '../../types/hikingTypes';
import { hasForecast, longDayLabel, timeLabel } from '../../utils/hiking';
import AvatarStack from './AvatarStack.vue';
import CourseWeather from './CourseWeather.vue';

/** 확정된 산행. 날씨, 특보, 준비물은 예보가 나온 뒤에만 보여 준다. */
const props = defineProps<{ plan: HikingPlan; candidate: HikingCandidate }>();

const router = useRouter();
const { cancelConfirmation } = useHikingPlanActions(toRef(() => props.plan.linkToken));

// 지난 산행은 날씨를 묻지 않는다.
const courseId = computed(() => (props.candidate.past ? 0 : props.candidate.courseId));
const startAt = computed(() => props.candidate.startAt);
const forecastQuery = useCourseForecast(courseId, startAt);
const forecast = computed(() => forecastQuery.data.value);
const isForecastReady = computed(() => !!forecast.value && hasForecast(forecast.value));
const warningsQuery = useCourseWarnings(computed(() => (isForecastReady.value ? courseId.value : 0)), startAt);
const packing = usePackingItems(courseId, startAt, isForecastReady);

const people = computed(() => props.plan.participants.filter(({ id }) => props.candidate.participantIds.includes(id)));
const warningTitles = computed(() => [...new Set((warningsQuery.data.value?.duringHike ?? []).map(({ title }) => title))]);
const warningLabel = computed(() => {
  if (warningsQuery.isError.value || warningsQuery.data.value?.available === false) return '확인할 수 없어요';
  if (!warningsQuery.data.value) return '확인하고 있어요';
  return warningTitles.value.join(', ') || '없음';
});
const packingLabel = computed(() => {
  if (packing.status.value === 'pending') return '고르고 있어요';
  if (packing.status.value === 'error') return '불러오지 못했어요';
  return packing.items.value.join(', ') || '없음';
});

function cancel() {
  cancelConfirmation.mutate(undefined, { onSuccess: () => router.replace({ query: { view: 'decide' } }) });
}
</script>

<template>
  <div class="columns" :class="{ single: candidate.past }">
    <div class="tg-photo">
      <img v-if="candidate.mountainImageUrl" :src="candidate.mountainImageUrl" alt="" />
      <div class="text">
        <p class="tg-eyebrow">{{ candidate.past ? '지난 산행' : '확정' }}<span class="plan-title">{{ plan.title }}</span></p>
        <h1 class="tg-title">{{ longDayLabel(candidate.startAt) }}<br />{{ candidate.mountainName }}</h1>
        <p class="detail">{{ timeLabel(candidate.startAt) }} 출발, {{ candidate.courseName }}</p>
        <div v-if="people.length" class="people">
          <AvatarStack :people="people" :my-id="plan.myParticipantId" />
          <span>{{ people.map(({ name }) => name).join(', ') }}</span>
        </div>
      </div>
    </div>
    <div class="info">
      <template v-if="!candidate.past">
        <CourseWeather v-if="forecast" :class="{ fill: !isForecastReady }" :forecast="forecast" />
        <p v-else class="tg-sub">{{ forecastQuery.isError.value ? '날씨를 불러오지 못했어요.' : '날씨를 확인하고 있어요.' }}</p>
        <dl v-if="isForecastReady">
          <div>
            <dt>특보</dt>
            <dd :class="{ warned: warningTitles.length }">{{ warningLabel }}</dd>
          </div>
          <div>
            <dt>준비물</dt>
            <dd>{{ packingLabel }}</dd>
          </div>
        </dl>
      </template>
      <p v-if="cancelConfirmation.error.value" class="tg-error" role="alert">{{ cancelConfirmation.error.value.message }}</p>
      <button
        v-if="plan.host && !candidate.past"
        type="button"
        class="tg-text-button cancel"
        :disabled="cancelConfirmation.isPending.value"
        @click="cancel"
      >확정 취소</button>
    </div>
  </div>
</template>

<style scoped>
.columns {
  display: grid;
  gap: 1rem;
}

.columns > * {
  min-width: 0;
}

/* 휴대폰에서는 사진을 화면 양옆까지 채운다. */
.tg-photo {
  height: 22rem;
  margin: -1rem -1.25rem 0;
}

.tg-photo .text {
  padding: 1.15rem 1.25rem;
}

.tg-photo .tg-title {
  margin-bottom: 0.4rem;
  font-size: 1.875rem;
}

.plan-title {
  margin-left: 0.5rem;
  color: var(--grey-100);
}

.people {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  margin-top: 1rem;
  font-size: 0.90625rem;
  line-height: 1.4;
}

.info {
  display: flex;
  flex-direction: column;
}

dl {
  margin: 0.4rem 0 0;
}

dl > div {
  display: flex;
  justify-content: space-between;
  gap: 1.5rem;
  padding: 1.05rem 0;
}

dl > div + div {
  border-top: 1px solid rgba(255, 255, 255, 0.13);
}

dt {
  flex: none;
  color: var(--grey-70);
  font-size: 0.875rem;
}

dd {
  margin: 0;
  font-size: 0.90625rem;
  font-weight: 700;
  line-height: 1.45;
  text-align: right;
  word-break: keep-all;
}

.warned {
  color: #ff9d9d;
}

.cancel {
  align-self: center;
  margin-top: 0.75rem;
  color: var(--grey-70);
}

@media (min-width: 900px) {
  .columns {
    grid-template-columns: 1fr 1fr;
    gap: 1.75rem;
  }

  .columns.single {
    max-width: 33rem;
    grid-template-columns: 1fr;
  }

  .tg-photo {
    height: 35rem;
    margin: 0;
    border-radius: 1.35rem;
  }

  .tg-photo .text {
    padding: 1.9rem 2rem;
  }

  .tg-photo .tg-title {
    font-size: 2.6rem;
  }

  .tg-photo .detail {
    font-size: 1rem;
  }

  .fill {
    display: flex;
    flex: 1;
    flex-direction: column;
    justify-content: center;
  }

  dl > div {
    padding: 1.25rem 0;
  }

  .cancel {
    align-self: flex-end;
  }
}
</style>
