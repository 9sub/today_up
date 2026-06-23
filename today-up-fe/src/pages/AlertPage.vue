<script setup lang="ts">
import { css } from '@emotion/css';
import { onBeforeUnmount, onMounted, ref } from 'vue';

interface SafetyAlertRow {
  id: number;
  area: string;
  type: string;
  level: string;
  message: string;
  announcedAt: string;
}

const rows = ref<SafetyAlertRow[]>([]);
const banner = ref('');
let eventSource: EventSource | null = null;

async function loadAlerts() {
  const res = await fetch('/api/dev/safety-alerts');
  if (res.ok) {
    rows.value = await res.json();
  }
}

function upsertAlert(alert: SafetyAlertRow) {
  rows.value = [alert, ...rows.value.filter((row) => row.id !== alert.id)];
  banner.value = `${alert.area} ${alert.type} ${alert.level}: ${alert.message}`;
  notify(alert);
}

function notify(alert: SafetyAlertRow) {
  if (!('Notification' in window)) return;
  if (Notification.permission === 'granted') {
    new Notification(`${alert.area} ${alert.type} ${alert.level}`, { body: alert.message });
    return;
  }
  if (Notification.permission === 'default') {
    Notification.requestPermission().then((permission) => {
      if (permission === 'granted') {
        new Notification(`${alert.area} ${alert.type} ${alert.level}`, { body: alert.message });
      }
    });
  }
}

function connectStream() {
  eventSource = new EventSource('/api/dev/safety-alerts/stream');
  eventSource.addEventListener('safety-alert', (event) => {
    upsertAlert(JSON.parse((event as MessageEvent).data));
  });
}

onMounted(() => {
  loadAlerts();
  connectStream();
});

onBeforeUnmount(() => {
  eventSource?.close();
});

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

const subtitleClass = css`
  margin-top: 0.4rem;
  color: var(--grey-70);
  font-size: var(--font-size-caption);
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

const bannerClass = css`
  width: min(75rem, 100%);
  margin-top: 1rem;
  border-radius: 0.5rem;
  padding: 1rem;
  background: #fff3cd;
  color: #533f03;
`;
</script>

<template>
  <main :class="wrapperClass">
    <h1>기상 특보</h1>
    <p :class="subtitleClass">실시간 특보 수신 대기 중</p>
    <p v-if="banner" :class="bannerClass">{{ banner }}</p>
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
        <tr v-for="row in rows" :key="row.id">
          <td>{{ row.area }}</td>
          <td>{{ row.type }}</td>
          <td>{{ row.level }}</td>
          <td>{{ new Date(row.announcedAt).toLocaleString() }}</td>
        </tr>
      </tbody>
    </table>
  </main>
</template>
