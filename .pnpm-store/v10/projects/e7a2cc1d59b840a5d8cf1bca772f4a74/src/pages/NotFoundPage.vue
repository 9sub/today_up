<script setup lang="ts">
import { useRouter } from 'vue-router';
import { css } from '@emotion/css';
import bg from '../assets/bg.png';

const router = useRouter();

const wrapperClass = css`
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  width: 100%;
  height: calc(100dvh - 5rem);
  gap: 4rem;
  padding-bottom: 5rem;
  box-sizing: border-box;
  color: var(--grey-100);
`;

const backgroundClass = css`
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  z-index: -1;
`;

const buttonClass = css`
  all: unset;
  color: var(--grey-100);
  font-size: var(--font-size-title);
  font-weight: var(--font-weight-bold);
  width: 10rem;
  height: 4rem;
  border-radius: 1rem;
  display: flex;
  justify-content: center;
  align-items: center;
  text-align: center;
  background-color: var(--status-normal-excellent);
  cursor: pointer;
`;
</script>

<template>
  <main :class="wrapperClass">
    <img :class="backgroundClass" :src="bg" alt="" />
    <h1>지금 들어오신 페이지는 없는 페이지입니다.</h1>
    <button :class="buttonClass" @click="router.push('/')">홈으로</button>
  </main>
</template>
