import { computed, type Ref } from 'vue';
import useApiQuery from './useApiQuery';
import type { MountainCourse } from '../types/mountainTypes';

export default function useCoursesData(selectedMountainId: Ref<number>) {
  return useApiQuery<MountainCourse[]>(
    computed(() => `/card/mountain/${selectedMountainId.value}/course`),
    {},
    {
      enabled: computed(() => selectedMountainId.value !== 0),
      retry: false,
      staleTime: 24 * 60 * 60 * 1000,
    },
  );
}
