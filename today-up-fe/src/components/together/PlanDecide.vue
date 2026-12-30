<script setup lang="ts">
import { computed, ref, toRef } from 'vue';
import { useHikingPlanActions } from '../../composables/useHikingPlans';
import useIsWide from '../../composables/useIsWide';
import type { HikingCandidate, HikingCandidateDraft, HikingPlan } from '../../types/hikingTypes';
import { dayLabel, voterCount, withDirection } from '../../utils/hiking';
import BaseSheet from './BaseSheet.vue';
import CandidateCard from './CandidateCard.vue';
import CandidatePicker from './CandidatePicker.vue';
import CopyLinkButton from './CopyLinkButton.vue';

/** 만든 사람이 후보 하나로 확정하는 화면. 갈 수 있는 사람이 많은 후보부터 보여 준다. */
const props = defineProps<{ plan: HikingPlan }>();

const MAX_CANDIDATES = 5;

const isWide = useIsWide();
const { addCandidate, confirm } = useHikingPlanActions(toRef(() => props.plan.linkToken));
const chosenId = ref<number | null>(null);
const isPickerOpen = ref(false);

const voters = computed(() => voterCount(props.plan));
const candidates = computed(() => [...props.plan.candidates].sort((a, b) =>
  Number(a.past) - Number(b.past)
  || b.participantIds.length - a.participantIds.length
  || a.startAt.localeCompare(b.startAt)));
// 직접 고르기 전에는 맨 위 후보가 골라져 있다.
const chosen = computed(() =>
  candidates.value.find(({ id, past }) => id === chosenId.value && !past) ?? candidates.value.find(({ past }) => !past));
const link = computed(() => `${window.location.origin}/together/${props.plan.linkToken}`);

function countLabel({ participantIds }: HikingCandidate) {
  const count = participantIds.length;
  return count > 1 && count === voters.value ? `${count}명 모두 가능` : `${count}명 가능`;
}

function add(candidate: HikingCandidateDraft) {
  addCandidate.mutate(candidate, { onSuccess: () => { isPickerOpen.value = false; } });
}

function openPicker() {
  addCandidate.reset();
  isPickerOpen.value = true;
}
</script>

<template>
  <div class="tg-row head">
    <div>
      <p class="tg-eyebrow">{{ voters ? `${voters}명이 골랐어요` : '아직 고른 친구가 없어요' }}</p>
      <h1 class="tg-title">어느 날로 정할까요?</h1>
      <p class="tg-sub">{{ chosen ? '확정하면 친구들도 같은 링크에서 볼 수 있어요.' : '후보 날짜가 모두 지났어요.' }}</p>
    </div>
    <div v-if="chosen" class="confirm">
      <button type="button" class="tg-button" :disabled="confirm.isPending.value" @click="confirm.mutate(chosen.id)">
        {{ dayLabel(chosen.startAt) }} {{ withDirection(chosen.mountainName) }} 확정
      </button>
    </div>
  </div>
  <p v-if="confirm.error.value" class="tg-error message" role="alert">{{ confirm.error.value.message }}</p>
  <ul class="candidates">
    <CandidateCard
      v-for="candidate in candidates"
      :key="candidate.id"
      :plan="plan"
      :candidate="candidate"
      :active="candidate.id === chosen?.id"
      photo-tag="label"
    >
      <template #corner>
        <input
          type="radio"
          name="candidate"
          :value="candidate.id"
          :checked="candidate.id === chosen?.id"
          :disabled="candidate.past"
          @change="chosenId = candidate.id"
        />
      </template>
      <strong class="count">{{ countLabel(candidate) }}</strong>
    </CandidateCard>
  </ul>
  <nav class="more" aria-label="산행 관리">
    <CopyLinkButton class="tg-text-button" :link="link" />
    <button v-if="plan.candidates.length < MAX_CANDIDATES" type="button" class="tg-text-button" @click="openPicker">후보 추가</button>
    <RouterLink v-if="chosen" class="tg-text-button" :to="{ query: {} }">나도 고르기</RouterLink>
  </nav>
  <BaseSheet v-if="isPickerOpen" title="후보 추가" :wide="isWide" @close="isPickerOpen = false">
    <CandidatePicker
      :candidates="plan.candidates"
      :max="MAX_CANDIDATES"
      :is-pending="addCandidate.isPending.value"
      :error-message="addCandidate.error.value?.message"
      @add="add"
    />
  </BaseSheet>
</template>

<style scoped src="./plan.css"></style>
<style scoped>
input {
  position: absolute;
  z-index: 1;
  top: 0.9rem;
  right: 0.9rem;
  display: grid;
  width: 1.65rem;
  height: 1.65rem;
  margin: 0;
  place-items: center;
  border: 2px solid var(--grey-100);
  border-radius: 50%;
  appearance: none;
  cursor: pointer;
}

input:checked {
  border-color: var(--primary-normal);
  background: var(--primary-normal);
}

input:checked::after {
  color: var(--grey-0);
  font-size: 0.875rem;
  font-weight: 700;
  line-height: 1;
  content: '✓';
}

input:disabled {
  visibility: hidden;
}

input:focus-visible {
  outline: 2px solid var(--grey-100);
  outline-offset: 3px;
}

.count {
  font-size: 0.875rem;
  font-weight: 700;
}

.more {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 0 1.75rem;
  margin-top: 1rem;
  padding-bottom: 5.5rem;
}

.head > .confirm {
  position: fixed;
  z-index: 2;
  right: 0;
  bottom: 0;
  left: 0;
  box-sizing: border-box;
  max-width: 35rem;
  margin: 0 auto;
  padding: 1.5rem 1.25rem calc(1.4rem + env(safe-area-inset-bottom));
  background: linear-gradient(transparent, #0b0b0b 34%);
}

@media (min-width: 900px) {
  .more {
    justify-content: flex-start;
    margin-top: 1.25rem;
    padding-bottom: 0;
  }

  .head > .confirm {
    position: static;
    flex: none;
    max-width: none;
    margin: 0;
    padding: 0;
    background: none;
  }
}
</style>
