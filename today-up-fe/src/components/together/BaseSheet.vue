<script setup lang="ts">
import { onMounted, ref } from 'vue';

/** 휴대폰에서는 아래에서 올라오고 PC에서는 가운데에 뜨는 창. 부모가 v-if로 열고, close를 받으면 닫는다. */
defineProps<{ title: string; wide?: boolean }>();
const emit = defineEmits<{ close: [] }>();

const dialog = ref<HTMLDialogElement>();
onMounted(() => dialog.value?.showModal());
</script>

<template>
  <Teleport to="body">
    <dialog ref="dialog" :class="{ wide }" :aria-label="title" @close="emit('close')" @click.self="dialog?.close()">
      <div class="body">
        <div class="head">
          <h2>{{ title }}</h2>
          <button type="button" aria-label="닫기" @click="dialog?.close()">×</button>
        </div>
        <slot />
      </div>
    </dialog>
  </Teleport>
</template>

<style scoped>
dialog {
  box-sizing: border-box;
  width: 100%;
  max-width: 35rem;
  max-height: 92dvh;
  margin: auto auto 0;
  padding: 0;
  overflow-y: auto;
  border: 0;
  border-radius: 1.5rem 1.5rem 0 0;
  background: #1c1c1c;
  color: var(--grey-100);
  animation: rise 200ms ease;
}

dialog::backdrop {
  background: rgba(0, 0, 0, 0.62);
}

.body {
  padding: 1.5rem 1.25rem calc(1.4rem + env(safe-area-inset-bottom));
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

h2 {
  font-size: 1.25rem;
  font-weight: 700;
}

.head button {
  width: 2.75rem;
  height: 2.75rem;
  margin: -0.6rem -0.75rem -0.6rem 0;
  border: 0;
  background: none;
  color: var(--grey-70);
  font-size: 1.5rem;
  cursor: pointer;
}

@keyframes rise {
  from {
    transform: translateY(2rem);
    opacity: 0;
  }
}

@media (min-width: 900px) {
  dialog {
    max-width: 27.5rem;
    margin: auto;
    border-radius: 1.5rem;
  }

  dialog.wide {
    max-width: 40rem;
  }

  .body {
    padding: 2rem;
  }

  h2 {
    font-size: 1.5rem;
  }
}

@media (prefers-reduced-motion: reduce) {
  dialog {
    animation: none;
  }
}
</style>
