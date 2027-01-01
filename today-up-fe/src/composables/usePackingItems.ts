import { onScopeDispose, ref, watch, type Ref } from 'vue';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';
const MAX_ITEMS = 5;

/** 꼭 챙길 준비물과 가장 조심할 점 한 문장. AI가 만드는 동안 서버가 연결을 열어 두었다가 다 되면 보내 준다. */
export default function usePackingItems(courseId: Ref<number>, startDateTime: Ref<string>, enabled: Ref<boolean>) {
  const items = ref<string[]>([]);
  const summary = ref('');
  const status = ref<'pending' | 'ready' | 'error'>('pending');
  let source: EventSource | null = null;

  const close = () => {
    source?.close();
    source = null;
  };

  watch([courseId, startDateTime, enabled], () => {
    close();
    items.value = [];
    summary.value = '';
    status.value = 'pending';
    if (!enabled.value) return;

    const params = new URLSearchParams({ startDateTime: startDateTime.value });
    source = new EventSource(`${API_BASE_URL}/api/card/course/${courseId.value}/packing-recommendation/stream?${params}`);
    source.addEventListener('recommendation', (event) => {
      const recommendation = JSON.parse((event as MessageEvent).data) as {
        source: string;
        summary: string;
        essentials: string[];
      };
      if (recommendation.source === 'PENDING') return;
      close();
      if (recommendation.source !== 'AI') {
        status.value = 'error';
        return;
      }
      items.value = recommendation.essentials.slice(0, MAX_ITEMS);
      summary.value = recommendation.summary;
      status.value = 'ready';
    });
    source.onerror = () => {
      close();
      status.value = 'error';
    };
  }, { immediate: true });
  onScopeDispose(close);

  return { items, summary, status };
}
