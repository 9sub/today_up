<script setup lang="ts">
import { computed, ref } from 'vue';
import { useRouter } from 'vue-router';
import { css } from '@emotion/css';
import MyPage from './MyPage.vue';
import useApiMutation from '../composables/useApiMutation';

const router = useRouter();
const loginId = ref('');
const password = ref('');
const autoLogin = ref(false);
const errorMessage = ref('');
const hasToken = computed(() => localStorage.getItem('accessToken') !== null || sessionStorage.getItem('accessToken') !== null);

const mutation = useApiMutation<{ loginId: string; password: string }, { value: string }>('/user/sign-in', 'POST', {
  onSuccess: (data) => {
    const token = typeof data === 'string' ? data : data.value;
    const storage = autoLogin.value ? localStorage : sessionStorage;
    storage.setItem('accessToken', token);
    router.push('/');
  },
  onError: (error) => {
    errorMessage.value = error.message;
  },
});

const submit = () => {
  errorMessage.value = '';
  mutation.mutate({ loginId: loginId.value, password: password.value });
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
  width: min(28rem, 100%);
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
  <MyPage v-if="hasToken" />
  <main v-else :class="wrapperClass">
    <form :class="formClass" @submit.prevent="submit">
      <h1>로그인</h1>
      <input v-model="loginId" :class="inputClass" placeholder="아이디" />
      <input v-model="password" :class="inputClass" type="password" placeholder="비밀번호" />
      <label><input v-model="autoLogin" type="checkbox" /> 자동 로그인</label>
      <p v-if="errorMessage">{{ errorMessage }}</p>
      <button :class="buttonClass" type="submit">로그인</button>
    </form>
  </main>
</template>
