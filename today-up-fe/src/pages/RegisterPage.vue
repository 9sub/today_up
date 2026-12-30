<script setup lang="ts">
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import TogetherLayout from '../components/together/TogetherLayout.vue';
import useApiMutation from '../composables/useApiMutation';

const route = useRoute();
const router = useRouter();
const loginId = ref('');
const password = ref('');
const nickname = ref('');
const errorMessage = ref('');

const mutation = useApiMutation('/user/sign-up', 'POST', {
  onSuccess: () => router.push({ path: '/login', query: route.query }),
  onError: (error) => {
    errorMessage.value = error.message;
  },
});

const submit = () => {
  errorMessage.value = '';
  mutation.mutate({ loginId: loginId.value, password: password.value, nickname: nickname.value });
};
</script>

<template>
  <TogetherLayout narrow>
    <form @submit.prevent="submit">
      <h1 class="tg-title">회원가입</h1>
      <input v-model="loginId" class="tg-input" placeholder="아이디" aria-label="아이디" autocomplete="username" required />
      <input v-model="password" class="tg-input" type="password" placeholder="비밀번호" aria-label="비밀번호" autocomplete="new-password" required />
      <input v-model="nickname" class="tg-input" placeholder="닉네임" aria-label="닉네임" autocomplete="nickname" required />
      <p v-if="errorMessage" class="tg-error" role="alert">{{ errorMessage }}</p>
      <button class="tg-button" type="submit" :disabled="mutation.isPending.value">가입하기</button>
      <RouterLink class="tg-text-button" :to="{ path: '/login', query: route.query }">로그인</RouterLink>
    </form>
  </TogetherLayout>
</template>

<style scoped>
form {
  display: grid;
  gap: 0.85rem;
  padding-top: 1.5rem;
}

h1 {
  margin-bottom: 0.75rem;
}

a {
  justify-self: center;
}
</style>
