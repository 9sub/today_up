import { computed, type Ref } from 'vue';
import useApiQuery from './useApiQuery';
import type { CourseWarnings, CurrentWarnings } from '../types/warningTypes';

// 서버가 5분마다 기상청에서 받으므로 화면도 그만큼마다 다시 묻는다.
const REFRESH_MS = 5 * 60 * 1000;

export function useCurrentWarnings() {
  return useApiQuery<CurrentWarnings>('/api/warnings', {}, { retry: 1, refetchInterval: REFRESH_MS });
}

export function useCourseWarnings(courseId: Ref<number>, startDateTime: Ref<string>) {
  return useApiQuery<CourseWarnings>(
    computed(() => `/api/courses/${courseId.value}/warnings`),
    computed(() => ({ startDateTime: startDateTime.value })),
    {
      retry: 1,
      refetchInterval: REFRESH_MS,
      enabled: computed(() => !!courseId.value),
      placeholderData: (prev: CourseWarnings | undefined) => prev,
    },
  );
}
