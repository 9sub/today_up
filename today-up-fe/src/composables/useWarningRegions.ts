import { useQuery } from '@tanstack/vue-query';
import regionsUrl from '../assets/warning-regions.json?url';
import type { WarningRegions } from '../types/warningTypes';

/** 특보구역 경계. 커서 화면 코드에 넣지 않고, 지도를 그릴 때 한 번만 받는다. */
export default function useWarningRegions() {
  return useQuery<WarningRegions>({
    queryKey: ['warning-regions'],
    queryFn: async () => {
      const res = await fetch(regionsUrl);
      if (!res.ok) throw new Error('특보구역 경계를 받지 못했습니다.');
      return res.json();
    },
    staleTime: Infinity,
    gcTime: Infinity,
  });
}
