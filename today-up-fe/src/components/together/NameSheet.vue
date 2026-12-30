<script setup lang="ts">
import { ref } from 'vue';
import BaseSheet from './BaseSheet.vue';

defineProps<{ isPending: boolean; errorMessage?: string }>();
const emit = defineEmits<{ submit: [name: string]; close: [] }>();

const MAX_NAME_LENGTH = 10;
const name = ref('');

function submit() {
  if (name.value.trim()) emit('submit', name.value.trim());
}
</script>

<template>
  <BaseSheet title="이름이 뭐예요?" @close="emit('close')">
    <p class="tg-sub">친구들이 누가 가는지 알 수 있게 보여 줘요.</p>
    <form @submit.prevent="submit">
      <label class="tg-input">
        <input v-model="name" :maxlength="MAX_NAME_LENGTH" aria-label="이름" autocomplete="nickname" autofocus />
        <small>{{ name.length }} / {{ MAX_NAME_LENGTH }}</small>
      </label>
      <p v-if="errorMessage" class="tg-error" role="alert">{{ errorMessage }}</p>
      <button type="submit" class="tg-button" :disabled="!name.trim() || isPending">확인</button>
    </form>
  </BaseSheet>
</template>

<style scoped>
form {
  display: grid;
  gap: 0.85rem;
  margin-top: 1.25rem;
}
</style>
