<script setup lang="ts">
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { css } from '@emotion/css';
import useApiMutation from '../composables/useApiMutation';

const router = useRouter();
const loginId = ref('');
const password = ref('');
const nickname = ref('');
const errorMessage = ref('');

const mutation = useApiMutation('/user/sign-up', 'POST', {
  onSuccess: () => router.push('/login'),
  onError: (error) => {
    errorMessage.value = error.message;
  },
});

const submit = () => {
  errorMessage.value = '';
  mutation.mutate({ loginId: loginId.value, password: password.value, nickname: nickname.value });
};

const wrapperClass = css`
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: calc(100dvh - 5rem);
  gap: 2.3rem;
  padding: 2rem;
  box-sizing: border-box;
  color: var(--grey-100);
`;

const formClass = css`
  width: min(32rem, 100%);
  display: flex;
  flex-direction: column;
  gap: 1rem;
`;

const inputClass = css`
  height: 3.5rem;
  padding: 0 1rem;
  border: 0;
  border-radius: 0.5rem;
`;

const buttonClass = css`
  height: 3.5rem;
  border: 0;
  border-radius: 0.5rem;
  background: var(--primary-normal);
  font-weight: var(--font-weight-bold);
`;
</script>

<template>
  <main :class="wrapperClass">
    <form :class="formClass" @submit.prevent="submit">
      <h1>회원가입</h1>
      <input v-model="loginId" :class="inputClass" placeholder="아이디" />
      <input v-model="password" :class="inputClass" type="password" placeholder="비밀번호" />
      <input v-model="nickname" :class="inputClass" placeholder="닉네임" />
      <p v-if="errorMessage">{{ errorMessage }}</p>
      <button :class="buttonClass" type="submit">가입하기</button>
    </form>
  </main>
</template>
