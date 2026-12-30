<script setup lang="ts">
import { computed, ref } from 'vue';
import { useRouter } from 'vue-router';
import BaseSheet from '../../components/together/BaseSheet.vue';
import CandidatePicker from '../../components/together/CandidatePicker.vue';
import TogetherLayout from '../../components/together/TogetherLayout.vue';
import { useCreateHikingPlan } from '../../composables/useHikingPlans';
import useIsWide from '../../composables/useIsWide';
import type { HikingCandidateDraft } from '../../types/hikingTypes';
import { dayLabel, timeLabel } from '../../utils/hiking';

const MIN_CANDIDATES = 2;
const MAX_CANDIDATES = 5;
const MAX_TITLE_LENGTH = 30;

const router = useRouter();
const isWide = useIsWide();
const title = ref('');
const candidates = ref<HikingCandidateDraft[]>([]);
const isPickerOpen = ref(false);
const createPlan = useCreateHikingPlan();

const hint = computed(() => {
  if (candidates.value.length < MIN_CANDIDATES) return `후보를 ${MIN_CANDIDATES}개 이상 넣어 주세요.`;
  return title.value.trim() ? '' : '산행 이름을 적어 주세요.';
});

function addCandidate(candidate: HikingCandidateDraft) {
  candidates.value = [...candidates.value, candidate].sort((a, b) => a.startAt.localeCompare(b.startAt));
  isPickerOpen.value = false;
}

function submit() {
  if (hint.value || createPlan.isPending.value) return;
  createPlan.mutate({ title: title.value.trim(), candidates: candidates.value }, {
    onSuccess: ({ linkToken }) => router.replace(`/together/${linkToken}/share`),
  });
}
</script>

<template>
  <TogetherLayout>
    <form @submit.prevent="submit">
      <label class="title">
        <span class="tg-label">새 산행</span>
        <input v-model="title" class="tg-title" :maxlength="MAX_TITLE_LENGTH" placeholder="산행 이름" autocomplete="off" />
      </label>

      <div class="columns">
        <section>
          <div class="tg-row list-head">
            <h2>어디로, 언제 갈까요?</h2>
            <span class="tg-label">{{ candidates.length }} / {{ MAX_CANDIDATES }}</span>
          </div>
          <ul>
            <li v-for="candidate in candidates" :key="`${candidate.courseId}|${candidate.startAt}`">
              <img v-if="candidate.mountainImageUrl" :src="candidate.mountainImageUrl" alt="" />
              <span>
                <b>{{ candidate.mountainName }}</b>
                {{ dayLabel(candidate.startAt) }} {{ timeLabel(candidate.startAt) }} · {{ candidate.courseName }}
              </span>
              <button
                type="button"
                :aria-label="`${candidate.mountainName} ${dayLabel(candidate.startAt)} 빼기`"
                @click="candidates = candidates.filter((item) => item !== candidate)"
              >×</button>
            </li>
          </ul>
          <button
            v-if="!isWide && candidates.length < MAX_CANDIDATES"
            type="button"
            class="tg-text-button point"
            @click="isPickerOpen = true"
          >+ 후보 추가</button>
          <div class="submit">
            <p v-if="createPlan.error.value" class="tg-error" role="alert">{{ createPlan.error.value.message }}</p>
            <p v-else-if="hint" class="tg-sub">{{ hint }}</p>
            <button type="submit" class="tg-button" :disabled="!!hint || createPlan.isPending.value">링크 만들기</button>
          </div>
        </section>
        <section v-if="isWide" class="panel">
          <h2>후보 추가</h2>
          <CandidatePicker :candidates="candidates" :max="MAX_CANDIDATES" @add="addCandidate" />
        </section>
      </div>
    </form>

    <BaseSheet v-if="!isWide && isPickerOpen" title="후보 추가" @close="isPickerOpen = false">
      <CandidatePicker :candidates="candidates" :max="MAX_CANDIDATES" @add="addCandidate" />
    </BaseSheet>
  </TogetherLayout>
</template>

<style scoped>
.title input {
  box-sizing: border-box;
  width: 100%;
  margin-top: 0.4rem;
  padding: 0 0 0.65rem;
  border: 0;
  border-bottom: 2px solid var(--primary-normal);
  border-radius: 0;
  outline: 0;
  background: none;
}

.title input::placeholder {
  color: var(--grey-40);
}

.columns {
  margin-top: 1.75rem;
  /* 아래에 붙어 있는 버튼에 마지막 후보가 가리지 않게 한다. */
  padding-bottom: 6rem;
}

h2 {
  font-size: 1rem;
  font-weight: 700;
}

.list-head {
  margin-bottom: 0.75rem;
}

ul {
  border-top: 1px solid rgba(255, 255, 255, 0.13);
}

li {
  display: flex;
  align-items: center;
  gap: 0.9rem;
  padding: 0.8rem 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.13);
}

li img {
  width: 3.4rem;
  height: 3.4rem;
  border-radius: 0.75rem;
  object-fit: cover;
}

li span {
  flex: 1;
  min-width: 0;
  color: var(--grey-70);
  font-size: 0.85rem;
  line-height: 1.4;
}

li b {
  display: block;
  margin-bottom: 0.15rem;
  color: var(--grey-100);
  font-size: 1rem;
  font-weight: 700;
}

li button {
  width: 2.75rem;
  height: 2.75rem;
  margin-right: -0.9rem;
  border: 0;
  background: none;
  color: var(--grey-70);
  font-size: 1.25rem;
  cursor: pointer;
}

.columns > section > .tg-text-button {
  padding: 1.1rem 0;
}

.submit {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  box-sizing: border-box;
  max-width: 35rem;
  margin: 0 auto;
  padding: 1.5rem 1.25rem calc(1.4rem + env(safe-area-inset-bottom));
  background: linear-gradient(transparent, #0b0b0b 30%);
}

.submit p {
  margin: 0 0 0.6rem;
  text-align: center;
}

@media (min-width: 900px) {
  .title input {
    padding-bottom: 0.75rem;
  }

  .columns {
    display: grid;
    grid-template-columns: 26rem minmax(0, 1fr);
    gap: 2.75rem;
    align-items: start;
    margin-top: 1.25rem;
    padding-bottom: 0;
  }

  h2 {
    font-size: 1.125rem;
  }

  .submit {
    position: static;
    max-width: none;
    padding: 1.75rem 0 0;
    background: none;
  }

  .submit .tg-button {
    min-height: 3.5rem;
  }

  .panel {
    padding: 1.1rem 1.75rem 1.25rem;
    border-radius: 1.25rem;
    background: rgba(255, 255, 255, 0.075);
  }
}
</style>
