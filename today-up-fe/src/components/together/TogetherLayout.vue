<script setup lang="ts">
import background from '../../assets/Bg-fixed.png';
import '../../styles/together.css';

defineProps<{ narrow?: boolean }>();
</script>

<template>
  <main :class="{ narrow }">
    <img :src="background" alt="" />
    <slot />
  </main>
</template>

<style scoped>
main {
  box-sizing: border-box;
  width: 100%;
  max-width: 35rem;
  min-height: calc(100dvh - 5rem);
  margin: 0 auto;
  padding: 1rem 1.25rem 2.5rem;
  color: var(--grey-100);
}

main > img {
  position: fixed;
  z-index: -1;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0.55;
  pointer-events: none;
}

@media (min-width: 900px) {
  main {
    max-width: 70rem;
    padding: 2rem 1.25rem 3rem;
  }

  main.narrow {
    max-width: 32.5rem;
  }
}
</style>
