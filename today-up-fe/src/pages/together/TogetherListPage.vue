<script setup lang="ts">
import { computed } from 'vue';
import AvatarStack from '../../components/together/AvatarStack.vue';
import TogetherLayout from '../../components/together/TogetherLayout.vue';
import { useHikingPlanList } from '../../composables/useHikingPlans';
import type { HikingPlan } from '../../types/hikingTypes';
import { confirmedCandidateOf, dayLabel, isPastPlan, mountainNames, timeLabel, voterCount } from '../../utils/hiking';

const { isLoggedIn, plans: hikingPlans, isLoading, error } = useHikingPlanList();

const plans = computed(() => hikingPlans.value.map((plan) => ({ ...toCard(plan), isPast: isPastPlan(plan) })));
const upcoming = computed(() => plans.value.filter(({ isPast }) => !isPast));
const past = computed(() => plans.value.filter(({ isPast }) => isPast));

function toCard(plan: HikingPlan) {
  const confirmed = confirmedCandidateOf(plan);
  const shown = confirmed ?? plan.candidates[0];
  const voters = plan.participants.filter(({ id }) =>
    confirmed ? confirmed.participantIds.includes(id) : plan.candidates.some(({ participantIds }) => participantIds.includes(id)));
  return {
    linkToken: plan.linkToken,
    title: plan.title,
    imageUrl: shown?.mountainImageUrl,
    isConfirmed: !!confirmed,
    eyebrow: confirmed
      ? `${dayLabel(confirmed.startAt)} ${timeLabel(confirmed.startAt)}`
      : plan.host ? '' : `${plan.hostName} 님의 초대`,
    detail: confirmed ? `${confirmed.mountainName} ${confirmed.courseName}` : `${mountainNames(plan)} · 후보 ${plan.candidates.length}개`,
    pastDetail: shown ? `${dayLabel(shown.startAt)} · ${shown.mountainName}` : '',
    voters,
    voterLabel: confirmed
      ? `${confirmed.participantIds.length}명이 함께 가요`
      : voterCount(plan) ? `${voterCount(plan)}명이 골랐어요` : '아직 고른 친구가 없어요',
    to: { path: `/together/${plan.linkToken}`, query: plan.host && !confirmed ? { view: 'decide' } : {} },
  };
}
</script>

<template>
  <TogetherLayout>
    <div class="tg-row head">
      <h1 class="tg-title">함께 가기</h1>
      <RouterLink class="tg-button fit new" to="/together/new">+ 새 산행</RouterLink>
    </div>

    <p v-if="isLoading" class="tg-sub">산행을 불러오고 있어요.</p>
    <p v-else-if="error" class="tg-error" role="alert">{{ error.message }}</p>
    <div v-else-if="!plans.length" class="empty">
      <strong>친구들과 갈 날을 정해 보세요</strong>
      <p class="tg-sub">후보를 넣고 링크를 보내면 친구들이 갈 수 있는 날을 골라요.</p>
    </div>

    <ul v-if="upcoming.length" class="cards">
      <li v-for="plan in upcoming" :key="plan.linkToken">
        <RouterLink class="tg-photo" :to="plan.to">
          <img v-if="plan.imageUrl" :src="plan.imageUrl" alt="" />
          <span class="tag" :class="{ open: !plan.isConfirmed }">{{ plan.isConfirmed ? '확정' : '고르는 중' }}</span>
          <div class="text">
            <p v-if="plan.eyebrow" class="date">{{ plan.eyebrow }}</p>
            <h2>{{ plan.title }}</h2>
            <p class="detail">{{ plan.detail }}</p>
            <div class="tg-row voters">
              <AvatarStack :people="plan.voters" />
              <span>{{ plan.voterLabel }}</span>
            </div>
          </div>
        </RouterLink>
      </li>
    </ul>

    <section v-if="past.length">
      <h2 class="tg-label">지난 산행</h2>
      <ul class="past">
        <li v-for="plan in past" :key="plan.linkToken">
          <RouterLink :to="`/together/${plan.linkToken}`">
            <img v-if="plan.imageUrl" :src="plan.imageUrl" alt="" />
            <span><b>{{ plan.title }}</b>{{ plan.pastDetail }}</span>
          </RouterLink>
        </li>
      </ul>
    </section>

    <p v-if="!isLoggedIn" class="login">
      내가 만든 산행은 <RouterLink :to="{ path: '/login', query: { redirect: '/together' } }">로그인</RouterLink>하면 보여요.
    </p>
  </TogetherLayout>
</template>

<style scoped>
.head {
  margin-bottom: 1.25rem;
}

.new {
  min-height: 2.5rem;
  padding: 0 0.95rem;
  border-radius: 999px;
  font-size: 0.875rem;
}

.empty {
  padding: 4rem 0;
  text-align: center;
}

.empty strong {
  font-size: 1.15rem;
  font-weight: 700;
}

.cards {
  display: grid;
  gap: 0.75rem;
}

.cards .tg-photo {
  display: block;
  height: 12.9rem;
  border-radius: 1.15rem;
  text-decoration: none;
}

.tag {
  position: absolute;
  z-index: 1;
  top: 0.9rem;
  right: 0.9rem;
  padding: 0.35rem 0.65rem;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.6);
  font-size: 0.75rem;
  font-weight: 700;
}

.tag.open {
  background: var(--primary-normal);
  color: var(--grey-0);
}

.voters {
  min-height: 1.95rem;
  margin-top: 0.75rem;
  font-size: 0.85rem;
}

.voters > :last-child {
  margin-left: auto;
}

section {
  margin-top: 1.75rem;
}

.login {
  margin-top: 1.75rem;
  color: var(--grey-70);
  font-size: 0.875rem;
  text-align: center;
}

.login a {
  color: var(--primary-normal);
  font-weight: 700;
}

.past {
  margin-top: 0.6rem;
  border-top: 1px solid rgba(255, 255, 255, 0.13);
}

.past a {
  display: flex;
  align-items: center;
  gap: 0.9rem;
  padding: 0.8rem 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.13);
  color: var(--grey-70);
  font-size: 0.85rem;
  text-decoration: none;
}

.past img {
  width: 3.4rem;
  height: 3.4rem;
  border-radius: 0.75rem;
  object-fit: cover;
}

.past b {
  display: block;
  margin-bottom: 0.25rem;
  color: var(--grey-100);
  font-size: 1rem;
  font-weight: 700;
}

@media (min-width: 900px) {
  .head {
    margin-bottom: 1.75rem;
  }

  .new {
    min-height: 3.25rem;
    padding: 0 1.6rem;
    border-radius: 0.875rem;
    font-size: 1rem;
  }

  .cards {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 1.25rem;
  }

  .cards .tg-photo {
    height: 18.1rem;
  }

  section {
    margin-top: 2.75rem;
  }
}
</style>
