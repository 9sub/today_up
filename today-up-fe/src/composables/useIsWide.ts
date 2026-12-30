import { onScopeDispose, ref } from 'vue';

/** 화면이 PC 배치를 쓸 만큼 넓은지. CSS의 together 화면 기준(900px)과 같아야 한다. */
export default function useIsWide() {
  const query = window.matchMedia('(min-width: 900px)');
  const isWide = ref(query.matches);
  const update = () => { isWide.value = query.matches; };
  query.addEventListener('change', update);
  onScopeDispose(() => query.removeEventListener('change', update));
  return isWide;
}
