<script setup lang="ts">
import { css } from '@emotion/css';

const wrapperClass = css`
  display: flex;
  flex-direction: column;
  align-items: center;
  min-height: calc(100dvh - 5rem);
  padding: 2rem;
  box-sizing: border-box;
  background: var(--grey-0);
  color: var(--grey-100);
`;

const tableClass = css`
  width: min(75rem, 100%);
  border-collapse: collapse;
  margin-top: 2rem;
  background: var(--grey-10);

  th,
  td {
    padding: 1rem;
    border-bottom: 1px solid var(--grey-30);
    text-align: left;
  }
`;

const rows = [
  { area: '서울/경기', type: '강풍', level: '주의', time: '확인 필요' },
  { area: '강원 산지', type: '호우', level: '관심', time: '확인 필요' },
  { area: '전국 주요 산', type: '폭염', level: '관심', time: '확인 필요' },
];
</script>

<template>
  <main :class="wrapperClass">
    <h1>기상 특보</h1>
    <table :class="tableClass">
      <thead>
        <tr>
          <th>지역</th>
          <th>종류</th>
          <th>단계</th>
          <th>발효 시각</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.area">
          <td>{{ row.area }}</td>
          <td>{{ row.type }}</td>
          <td>{{ row.level }}</td>
          <td>{{ row.time }}</td>
        </tr>
      </tbody>
    </table>
  </main>
</template>
