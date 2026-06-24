<script setup lang="ts">
import { css } from '@emotion/css';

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
</script>

<template>
  <main :class="wrapperClass">
    <section :class="sectionClass">
      <h1>마이페이지</h1>
      <p>최근 이용 내역이 표시됩니다.</p>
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
