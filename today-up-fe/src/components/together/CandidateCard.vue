<script setup lang="ts">
import { computed } from 'vue';
import type { HikingCandidate, HikingPlan } from '../../types/hikingTypes';
import { dayLabel, timeLabel } from '../../utils/hiking';
import AvatarStack from './AvatarStack.vue';
import CandidateWeather from './CandidateWeather.vue';

/** 후보 하나. 사람들 옆에 놓을 것(고르기 버튼, 인원)은 기본 slot으로, 사진 오른쪽 위에 놓을 것은 corner로 받는다. */
const props = defineProps<{ plan: HikingPlan; candidate: HikingCandidate; active: boolean; photoTag?: 'div' | 'label' }>();

const people = computed(() => props.plan.participants.filter(({ id }) => props.candidate.participantIds.includes(id)));
</script>

<template>
  <li :class="{ active, past: candidate.past }">
    <component :is="photoTag ?? 'div'" class="tg-photo">
      <img v-if="candidate.mountainImageUrl" :src="candidate.mountainImageUrl" alt="" />
      <slot name="corner" />
      <div class="text">
        <p class="date">{{ dayLabel(candidate.startAt) }} {{ timeLabel(candidate.startAt) }}</p>
        <h2>{{ candidate.mountainName }}</h2>
        <p class="detail">{{ candidate.courseName }}</p>
      </div>
    </component>
    <div class="info">
      <CandidateWeather :candidate="candidate" />
      <div class="tg-row people">
        <AvatarStack :people="people" :my-id="plan.myParticipantId" />
        <slot />
      </div>
    </div>
  </li>
</template>

<style scoped>
li {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1.5px solid transparent;
  border-radius: 1.15rem;
  background: rgba(255, 255, 255, 0.075);
}

li.active {
  border-color: var(--primary-normal);
}

li.past {
  opacity: 0.5;
}

.tg-photo {
  display: block;
  height: 8.1rem;
}

label.tg-photo {
  cursor: pointer;
}

.info {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.85rem 1rem 0.9rem;
}

.people {
  min-height: 2.5rem;
}

.people > :last-child {
  margin-left: auto;
}

@media (min-width: 900px) {
  .tg-photo {
    height: 12.5rem;
  }

  .tg-photo h2 {
    font-size: 1.5625rem;
  }

  .info {
    gap: 1.1rem;
    padding: 1.1rem 1.25rem 1.25rem;
  }
}
</style>
