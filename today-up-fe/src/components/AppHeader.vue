<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { css } from '@emotion/css';
import logoImage from '../assets/mainImg.png';

const route = useRoute();
const router = useRouter();

const isForecastPage = computed(() => route.path.includes('/forecast'));
const isTogetherPage = computed(() => route.path.startsWith('/together'));
const isBackgroundPage = computed(() =>
  ['/alert'].some((path) => route.path.includes(path)),
);

const headerClass = computed(
  () => css`
    position: sticky;
    top: 0;
    z-index: 10000;
    display: flex;
    align-items: flex-end;
    width: 100%;
    height: 5rem;
    padding: 0 4rem;
    box-sizing: border-box;
    background: ${isForecastPage.value
      ? 'linear-gradient(to bottom, rgba(0, 0, 0, 0.5) 0%, rgba(0, 0, 0, 0) 100%)'
      : isBackgroundPage.value
        ? 'var(--grey-0)'
        : isTogetherPage.value
          ? 'linear-gradient(to bottom, #000 60%, transparent)'
          : 'transparent'};
  `,
);

const navClass = css`
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: center;
`;

const logoClass = css`
  all: unset;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  width: clamp(7.5rem, 15vw, 11rem);
  height: 2.2rem;
`;

const logoImageClass = css`
  display: block;
  width: 100%;
  height: 100%;
  object-fit: contain;
  object-position: left center;
`;

const navListClass = css`
  display: flex;
  gap: 1.25rem;
  align-items: center;
`;

const linkClass = css`
  color: var(--grey-100);
  text-decoration: none;
  font-size: var(--font-size-caption);
  font-weight: var(--font-weight-medium);
  opacity: 0.88;

  &.router-link-active {
    color: var(--primary-normal);
    opacity: 1;
  }
`;

const iconButtonClass = css`
  all: unset;
  cursor: pointer;
  color: var(--grey-100);
  font-size: 2rem;
  line-height: 1;
`;
</script>

<template>
  <header :class="headerClass">
    <nav :class="navClass">
      <template v-if="isForecastPage">
        <button
          :class="iconButtonClass"
          aria-label="뒤로가기"
          @click="router.push('/')"
        >
          ‹
        </button>
        <h1 class="forecast-title">일기 예보</h1>
      </template>
      <button v-else :class="logoClass" aria-label="오늘오름 홈" @click="router.push('/')">
        <img :class="logoImageClass" :src="logoImage" alt="오늘오름" />
      </button>

      <div :class="navListClass">
        <RouterLink :class="linkClass" to="/">홈</RouterLink>
        <RouterLink :class="linkClass" to="/forecast">예보</RouterLink>
        <RouterLink :class="linkClass" to="/alert">특보</RouterLink>
        <RouterLink :class="[linkClass, { 'router-link-active': isTogetherPage }]" to="/together">함께 가기</RouterLink>
        <!-- <RouterLink :class="linkClass" to="/report">제보</RouterLink> -->
      </div>
    </nav>
  </header>
</template>

<style scoped>
.forecast-title {
  color: var(--grey-100);
  font-size: var(--font-size-label);
  font-weight: var(--font-weight-bold);
}

@media (max-width: 768px) {
  header {
    padding: 0 1rem !important;
  }

  a {
    white-space: nowrap;
  }
}
</style>
