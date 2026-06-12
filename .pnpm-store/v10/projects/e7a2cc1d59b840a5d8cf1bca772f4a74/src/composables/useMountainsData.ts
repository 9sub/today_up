import useApiQuery from './useApiQuery';
import type { MountainData } from '../types/mountainTypes';

export default function useMountainsData() {
  return useApiQuery<MountainData[]>('/card/mountain', {}, {
    retry: false,
    staleTime: 5 * 60 * 1000,
    placeholderData: (prev: MountainData[] | undefined) => prev,
  });
}
