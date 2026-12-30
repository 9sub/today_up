<script setup lang="ts">
import { computed, ref, toRef } from 'vue';
import { useHikingPlanActions } from '../../composables/useHikingPlans';
import type { HikingCandidate, HikingPlan } from '../../types/hikingTypes';
import { ApiError } from '../../utils/apiRequest';
import CandidateCard from './CandidateCard.vue';
import NameSheet from './NameSheet.vue';

/** 갈 수 있는 후보를 고르는 화면. 처음 고를 때 한 번만 이름을 묻는다. */
const props = defineProps<{ plan: HikingPlan }>();

const { join, vote } = useHikingPlanActions(toRef(() => props.plan.linkToken));
const waitingForName = ref<HikingCandidate | null>(null);
const errorMessage = ref('');

const isAllPast = computed(() => props.plan.candidates.every(({ past }) => past));
const isPending = computed(() => join.isPending.value || vote.isPending.value);
const isMine = (candidate: HikingCandidate) =>
  props.plan.myParticipantId !== null && candidate.participantIds.includes(props.plan.myParticipantId);

async function toggle(candidate: HikingCandidate) {
  errorMessage.value = '';
  if (props.plan.myParticipantId === null) {
    join.reset();
    waitingForName.value = candidate;
    return;
  }
  await sendVote(candidate, !isMine(candidate));
}

async function joinAndVote(name: string) {
  const candidate = waitingForName.value;
  try {
    await join.mutateAsync(name);
  } catch {
    return; // 이름 창에 이유가 나온다.
  }
  waitingForName.value = null;
  if (candidate) await sendVote(candidate, true);
}

async function sendVote(candidate: HikingCandidate, canGo: boolean) {
  try {
    await vote.mutateAsync({ candidateId: candidate.id, canGo });
  } catch (error) {
    errorMessage.value = error instanceof ApiError ? error.message : '저장하지 못했어요. 인터넷 연결을 확인해 주세요.';
  }
}
</script>

<template>
  <div class="tg-row head">
    <div>
      <p class="tg-eyebrow">{{ plan.hostName }} 님의 초대</p>
      <h1 class="tg-title">{{ plan.title }}</h1>
      <p class="tg-sub">{{ isAllPast ? '후보 날짜가 모두 지났어요.' : '갈 수 있는 날을 모두 골라 주세요.' }}</p>
    </div>
    <RouterLink v-if="plan.host" class="tg-button quiet fit" :to="{ query: { view: 'decide' } }">날짜 정하기</RouterLink>
  </div>
  <p v-if="errorMessage" class="tg-error message" role="alert">{{ errorMessage }}</p>
  <ul class="candidates">
    <CandidateCard
      v-for="candidate in plan.candidates"
      :key="candidate.id"
      :plan="plan"
      :candidate="candidate"
      :active="isMine(candidate)"
    >
      <button
        type="button"
        class="pick"
        :aria-pressed="isMine(candidate)"
        :disabled="candidate.past || isPending"
        @click="toggle(candidate)"
      ><span v-if="isMine(candidate)" aria-hidden="true">✓&nbsp;</span>갈 수 있어요</button>
    </CandidateCard>
  </ul>
  <NameSheet
    v-if="waitingForName"
    :is-pending="isPending"
    :error-message="join.error.value?.message"
    @submit="joinAndVote"
    @close="waitingForName = null"
  />
</template>

<style scoped src="./plan.css"></style>
<style scoped>
.pick {
  height: 2.5rem;
  padding: 0 1rem;
  border: 0;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  color: var(--grey-100);
  font-size: 0.875rem;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
}

.pick[aria-pressed='true'] {
  background: var(--primary-normal);
  color: var(--grey-0);
}

.pick:disabled {
  cursor: default;
}

.pick:focus-visible {
  outline: 2px solid var(--grey-100);
  outline-offset: 2px;
}
</style>
