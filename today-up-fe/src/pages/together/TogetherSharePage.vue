<script setup lang="ts">
import { computed, ref } from 'vue';
import { useRoute } from 'vue-router';
import CopyLinkButton from '../../components/together/CopyLinkButton.vue';
import TogetherLayout from '../../components/together/TogetherLayout.vue';
import { useHikingPlan } from '../../composables/useHikingPlans';
import useIsWide from '../../composables/useIsWide';
import { mountainNames } from '../../utils/hiking';

const route = useRoute();
const isWide = useIsWide();
const linkToken = computed(() => String(route.params.linkToken));
const link = computed(() => `${window.location.origin}/together/${linkToken.value}`);
const planQuery = useHikingPlan(linkToken);
const plan = computed(() => planQuery.data.value);
const linkElement = ref<HTMLElement>();

// 복사가 막힌 브라우저에서는 직접 복사할 수 있게 주소를 골라 둔다.
function selectLink() {
  if (linkElement.value) window.getSelection()?.selectAllChildren(linkElement.value);
}
</script>

<template>
  <TogetherLayout narrow>
    <header>
      <h1 class="tg-title">링크를 친구들에게 보내세요</h1>
      <p class="tg-sub">로그인 없이 바로 고를 수 있어요.</p>
    </header>
    <p v-if="planQuery.isError.value" class="tg-error" role="alert">{{ planQuery.error.value?.message }}</p>
    <div class="invitation">
      <div class="tg-photo">
        <img v-if="plan?.candidates[0]?.mountainImageUrl" :src="plan.candidates[0].mountainImageUrl" alt="" />
        <div v-if="plan" class="text">
          <p class="date">{{ plan.hostName }} 님의 초대</p>
          <h2>{{ plan.title }}</h2>
          <p class="detail">{{ mountainNames(plan) }} · 후보 {{ plan.candidates.length }}개</p>
        </div>
      </div>
      <div class="tg-row link">
        <p ref="linkElement">{{ link }}</p>
        <CopyLinkButton v-if="isWide" class="tg-button fit" :link="link" @fail="selectLink" />
      </div>
    </div>
    <div class="actions">
      <CopyLinkButton v-if="!isWide" class="tg-button" :link="link" @fail="selectLink" />
      <RouterLink class="tg-text-button" :to="`/together/${linkToken}`">나도 고르러 가기</RouterLink>
    </div>
  </TogetherLayout>
</template>

<style scoped>
header {
  margin: 0.75rem 0 1.75rem;
}

.invitation {
  overflow: hidden;
  border-radius: 1.15rem;
  background: rgba(255, 255, 255, 0.075);
}

.tg-photo {
  height: 13.1rem;
}

.link {
  padding: 1rem 1.15rem;
  color: var(--grey-70);
  font-size: 0.875rem;
  line-height: 1.4;
}

.link p {
  overflow: hidden;
  min-width: 0;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.actions {
  display: grid;
  gap: 0.5rem;
  justify-items: center;
  margin-top: 1.25rem;
}

@media (min-width: 900px) {
  header {
    margin: 1rem 0 2rem;
    text-align: center;
  }

  .tg-title {
    font-size: 2rem;
  }

  .tg-photo {
    height: 16.9rem;
  }

  .link {
    padding: 0.85rem 0.85rem 0.85rem 1.5rem;
  }

  .link .tg-button {
    min-height: 2.9rem;
  }
}
</style>
