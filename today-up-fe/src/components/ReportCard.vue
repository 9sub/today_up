<script setup lang="ts">
import { css } from '@emotion/css';
import type { CardData } from '../types/reportCardTypes';
import { formatTimeDifference } from '../utils/utils';

const props = defineProps<{ card: CardData }>();

const cardClass = css`
  flex: 0 0 20rem;
  min-height: 28rem;
  border-radius: 0.5rem;
  overflow: hidden;
  background: var(--grey-100);
  color: var(--grey-10);
  box-shadow: 0 1rem 2rem rgba(0, 0, 0, 0.25);
`;

const imageClass = css`
  width: 100%;
  height: 14rem;
  object-fit: cover;
  background: var(--grey-90);
`;

const bodyClass = css`
  padding: 1rem;
`;

const chipClass = css`
  display: inline-flex;
  margin: 0.25rem 0.25rem 0 0;
  padding: 0.375rem 0.625rem;
  border-radius: 999px;
  background: var(--grey-98);
  color: var(--grey-30);
  font-size: 0.8125rem;
`;
</script>

<template>
  <article :class="cardClass">
    <img :class="imageClass" :src="props.card.imageUrl" :alt="props.card.content" />
    <div :class="bodyClass">
      <strong>{{ props.card.nickname }}</strong>
      <span> · {{ formatTimeDifference(props.card.createdAt) }}</span>
      <p>{{ props.card.content }}</p>
      <div>
        <span
          v-for="keyword in [
            ...(props.card.weatherKeywords ?? []),
            ...(props.card.rainKeywords ?? []),
            ...(props.card.etceteraKeywords ?? []),
          ]"
          :key="keyword"
          :class="chipClass"
        >
          {{ keyword }}
        </span>
      </div>
      <p>♥ {{ props.card.likeCount ?? 0 }}</p>
    </div>
  </article>
</template>
