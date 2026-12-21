<script setup lang="ts">
import type { Warning } from '../types/warningTypes';
import { isSevere } from '../utils/warnings';

defineProps<{ warning: Warning }>();
</script>

<template>
  <b :class="{ severe: isSevere(warning), preliminary: warning.level === 'PRELIMINARY' }">{{ warning.title }}</b>
</template>

<style scoped>
b {
  display: inline-block;
  padding: 0.16rem 0.6rem;
  border: 1px solid #ffb74d;
  border-radius: 999px;
  background: #ffb74d;
  color: #2b1900;
  font-size: 0.82rem;
  font-weight: 700;
  line-height: 1.4;
  text-shadow: none;
  white-space: nowrap;
}

.severe {
  border-color: #e5484d;
  background: #c62a2f;
  color: #fff;
}

.preliminary {
  background: #2b1900;
  color: #ffd699;
}
</style>
