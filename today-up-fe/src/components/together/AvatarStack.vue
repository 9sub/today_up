<script setup lang="ts">
import { computed } from 'vue';
import type { HikingParticipant } from '../../types/hikingTypes';
import { avatarBackground } from '../../utils/hiking';

const MAX_SHOWN = 5;

const props = defineProps<{ people: HikingParticipant[]; myId?: number | null }>();

const shown = computed(() => props.people.slice(0, MAX_SHOWN));
const names = computed(() => props.people.map(({ name }) => name).join(', '));
</script>

<template>
  <div v-if="people.length" class="stack" role="img" :aria-label="names" :title="names">
    <span
      v-for="person in shown"
      :key="person.id"
      :class="{ me: person.id === myId }"
      :style="{ background: avatarBackground(person.joinOrder) }"
    >{{ person.id === myId ? '나' : [...person.name][0] }}</span>
    <span v-if="people.length > MAX_SHOWN" class="more">+{{ people.length - MAX_SHOWN }}</span>
  </div>
</template>

<style scoped>
.stack {
  display: flex;
  flex: none;
}

span {
  display: grid;
  box-sizing: border-box;
  width: 1.95rem;
  height: 1.95rem;
  place-items: center;
  border: 2px solid #161616;
  border-radius: 50%;
  color: var(--grey-100);
  font-size: 0.8125rem;
  font-weight: 700;
}

span + span {
  margin-left: -0.4rem;
}

.me {
  border-color: var(--primary-normal);
}

.more {
  background: var(--grey-30);
  font-size: 0.7rem;
}
</style>
