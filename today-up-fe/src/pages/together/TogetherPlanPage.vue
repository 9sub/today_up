<script setup lang="ts">
import { computed, watch } from 'vue';
import { useRoute } from 'vue-router';
import PlanConfirmed from '../../components/together/PlanConfirmed.vue';
import PlanDecide from '../../components/together/PlanDecide.vue';
import PlanPick from '../../components/together/PlanPick.vue';
import TogetherLayout from '../../components/together/TogetherLayout.vue';
import { useHikingPlan } from '../../composables/useHikingPlans';
import { ApiError } from '../../utils/apiRequest';
import { confirmedCandidateOf } from '../../utils/hiking';
import { rememberOpenedPlan } from '../../utils/openedPlans';

/** 링크를 열면 나오는 화면. 확정됐으면 결과를, 만든 사람이 정하러 왔으면 확정 화면을, 나머지는 고르는 화면을 보여 준다. */
const route = useRoute();
const linkToken = computed(() => String(route.params.linkToken));
const planQuery = useHikingPlan(linkToken);

const plan = computed(() => planQuery.data.value);
const confirmed = computed(() => (plan.value ? confirmedCandidateOf(plan.value) : null));
const isDeciding = computed(() => !!plan.value?.host && route.query.view === 'decide');

// 만든 사람은 로그인하면 자기 목록에 나오므로 남기지 않는다.
watch(() => plan.value && !plan.value.host && plan.value.linkToken, (openedLink) => {
  if (openedLink) rememberOpenedPlan(openedLink);
}, { immediate: true });

const errorMessage = computed(() => {
  const error = planQuery.error.value;
  if (error instanceof ApiError && error.status === 404) return '산행을 찾을 수 없어요. 받은 링크가 맞는지 확인해 주세요.';
  return '산행을 불러오지 못했어요. 잠시 뒤 다시 열어 주세요.';
});
</script>

<template>
  <TogetherLayout>
    <template v-if="plan">
      <PlanConfirmed v-if="confirmed" :plan="plan" :candidate="confirmed" />
      <PlanDecide v-else-if="isDeciding" :plan="plan" />
      <PlanPick v-else :plan="plan" />
    </template>
    <p v-else-if="planQuery.isError.value" class="tg-error" role="alert">{{ errorMessage }}</p>
    <p v-else class="tg-sub">산행을 불러오고 있어요.</p>
  </TogetherLayout>
</template>
