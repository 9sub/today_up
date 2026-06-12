import { computed, type MaybeRefOrGetter, toValue } from 'vue';
import { useQuery, type UseQueryOptions } from '@tanstack/vue-query';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';

const getToken = () => localStorage.getItem('accessToken') ?? sessionStorage.getItem('accessToken');

export default function useApiQuery<TResponse = unknown>(
  url: MaybeRefOrGetter<string>,
  params: MaybeRefOrGetter<Record<string, unknown> | undefined> = undefined,
  options: Omit<UseQueryOptions<TResponse, Error, TResponse, readonly unknown[]>, 'queryKey' | 'queryFn'> = {},
) {
  const queryKey = computed(() => [toValue(url), toValue(params) ?? {}] as const);

  return useQuery<TResponse, Error, TResponse, readonly unknown[]>({
    queryKey,
    queryFn: async () => {
      const currentParams = toValue(params);
      const queryString =
        currentParams && Object.keys(currentParams).length
          ? `?${new URLSearchParams(currentParams as Record<string, string>).toString()}`
          : '';
      const token = getToken();
      const res = await fetch(`${API_BASE_URL}${toValue(url)}${queryString}`, {
        method: 'GET',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
      });

      if (!res.ok) {
        const errorData = await res.json().catch(() => ({}));
        throw new Error(errorData.message || 'API 요청 실패');
      }
      return res.json() as Promise<TResponse>;
    },
    ...options,
  });
}
