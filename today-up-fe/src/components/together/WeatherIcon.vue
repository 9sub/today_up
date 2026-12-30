<script setup lang="ts">
import iconPath from '../../assets/iconPath';

defineProps<{ name: string }>();
</script>

<template>
  <svg v-if="iconPath[name]" :class="{ sunny: name === 'clear-day' }" viewBox="0 0 24 24" aria-hidden="true">
    <path :d="iconPath[name]" />
  </svg>
</template>

<style scoped>
svg {
  flex: none;
  width: 1.2rem;
  height: 1.2rem;
  fill: none;
  stroke: var(--accent-weather-cloudy);
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.sunny {
  stroke: var(--accent-weather-sunny);
}
</style>
