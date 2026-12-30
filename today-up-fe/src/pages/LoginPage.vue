<script setup lang="ts">
import { computed, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import TogetherLayout from '../components/together/TogetherLayout.vue';
import useApiMutation from '../composables/useApiMutation';

const route = useRoute();
const router = useRouter();
const loginId = ref('');
const password = ref('');
const autoLogin = ref(false);
const errorMessage = ref('');
// 로그인이 필요한 화면에서 왔으면 그 화면으로 돌려보낸다. 다른 사이트 주소는 받지 않는다.
const redirect = computed(() => {
  const path = route.query.redirect;
  return typeof path === 'string' && /^\/(?!\/)/.test(path) ? path : '/';
});

const mutation = useApiMutation<{ loginId: string; password: string }, { accessToken: string }>('/user/sign-in', 'POST', {
  onSuccess: (data) => {
    const token = typeof data === 'string' ? data : data.accessToken;
    localStorage.removeItem('accessToken');
    sessionStorage.removeItem('accessToken');
    (autoLogin.value ? localStorage : sessionStorage).setItem('accessToken', token);
    router.replace(redirect.value);
  },
  onError: (error) => {
    errorMessage.value = error.message;
  },
});

const submit = () => {
  errorMessage.value = '';
  mutation.mutate({ loginId: loginId.value, password: password.value });
};
</script>

<template>
  <TogetherLayout narrow>
    <form @submit.prevent="submit">
      <div>
        <h1 class="tg-title">로그인</h1>
        <p v-if="redirect.startsWith('/together')" class="tg-sub">산행을 만드는 사람만 로그인해요. 링크를 받은 친구는 필요 없어요.</p>
      </div>
      <input v-model="loginId" class="tg-input" placeholder="아이디" aria-label="아이디" autocomplete="username" required />
      <input v-model="password" class="tg-input" type="password" placeholder="비밀번호" aria-label="비밀번호" autocomplete="current-password" required />
      <label><input v-model="autoLogin" type="checkbox" /> 자동 로그인</label>
      <p v-if="errorMessage" class="tg-error" role="alert">{{ errorMessage }}</p>
      <button class="tg-button" type="submit" :disabled="mutation.isPending.value">로그인</button>
      <RouterLink class="tg-text-button" :to="{ path: '/register', query: route.query }">회원가입</RouterLink>
    </form>
  </TogetherLayout>
</template>

<style scoped>
form {
  display: grid;
  gap: 0.85rem;
  padding-top: 1.5rem;
}

form > div {
  margin-bottom: 0.75rem;
}

label {
  color: var(--grey-80);
  font-size: 0.875rem;
}

label input {
  accent-color: var(--primary-normal);
}

a {
  justify-self: center;
}
</style>
