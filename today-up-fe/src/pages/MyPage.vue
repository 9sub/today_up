<script setup lang="ts">
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import { css } from '@emotion/css';
import { validateAccessToken } from '../utils/utils';

const router = useRouter();
const isValidLogin = computed(() => validateAccessToken());

const logout = () => {
  localStorage.removeItem('accessToken');
  sessionStorage.removeItem('accessToken');
  router.push('/login');
};

const wrapperClass = css`
  display: flex;
  flex-direction: column;
  width: min(75rem, calc(100vw - 2rem));
  margin: 0 auto 2rem;
  gap: 3.5rem;
  color: var(--grey-100);
`;

const sectionClass = css`
  padding: 1.5rem;
  border-radius: 0.5rem;
  background: var(--grey-10);
`;

const buttonClass = css`
  width: max-content;
  border: 0;
  border-radius: 0.5rem;
  padding: 0.75rem 1rem;
  background: var(--primary-normal);
  font-weight: var(--font-weight-bold);
`;
</script>

<template>
  <main :class="wrapperClass">
    <section :class="sectionClass">
      <h1>마이페이지</h1>
      <p v-if="isValidLogin">로그인 정보가 확인되었습니다.</p>
      <p v-else>로그인 유효 기간이 지났습니다.</p>
      <button v-if="isValidLogin" :class="buttonClass" @click="logout">로그아웃</button>
      <button v-else :class="buttonClass" @click="router.push('/login')">로그인하기</button>
    </section>
    <section :class="sectionClass">
      <h2>최근 산행</h2>
      <p>최근 조회한 산행 예보가 표시됩니다.</p>
    </section>
    <section :class="sectionClass">
      <h2>내 제보</h2>
      <p>작성한 제보 목록이 표시됩니다.</p>
    </section>
    <section :class="sectionClass">
      <h2>좋아요한 제보</h2>
      <p>관심 표시한 제보 목록이 표시됩니다.</p>
    </section>
  </main>
</template>
