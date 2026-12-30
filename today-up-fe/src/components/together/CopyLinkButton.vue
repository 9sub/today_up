<script setup lang="ts">
import { ref } from 'vue';
import { copyText } from '../../utils/copyText';

const props = defineProps<{ link: string }>();
const emit = defineEmits<{ fail: [] }>();

const label = ref('링크 복사');

async function copy() {
  if (await copyText(props.link)) {
    label.value = '복사했어요';
    window.setTimeout(() => { label.value = '링크 복사'; }, 2000);
    return;
  }
  label.value = '주소를 직접 복사해 주세요';
  emit('fail');
}
</script>

<template>
  <button type="button" aria-live="polite" @click="copy">{{ label }}</button>
</template>
