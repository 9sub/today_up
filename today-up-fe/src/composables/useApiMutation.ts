import { useMutation, type UseMutationOptions } from '@tanstack/vue-query';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';

type Method = 'POST' | 'PUT' | 'DELETE' | 'PATCH';

const getToken = () => localStorage.getItem('accessToken') ?? sessionStorage.getItem('accessToken');

export default function useApiMutation<TRequest = unknown, TResponse = unknown>(
  url: string,
  method: Method = 'POST',
  options?: UseMutationOptions<TResponse | string, Error, TRequest>,
  params?: Record<string, unknown>,
) {
  return useMutation<TResponse | string, Error, TRequest>({
    mutationFn: async (body: TRequest) => {
      const token = getToken();
      const isFormData = body instanceof FormData;
      const queryString =
        params && Object.keys(params).length
          ? `?${new URLSearchParams(params as Record<string, string>).toString()}`
          : '';
      const headers: HeadersInit = isFormData
        ? token
          ? { Authorization: `Bearer ${token}` }
          : {}
        : {
            'Content-Type': 'application/json',
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
          };

      const res = await fetch(`${API_BASE_URL}${url}${queryString}`, {
        method,
        headers,
        body: isFormData ? body : JSON.stringify(body),
      });
      const text = await res.text();

      if (!res.ok) {
        let errorMessage = 'API 요청 실패';
        try {
          errorMessage = JSON.parse(text).message || errorMessage;
        } catch {
          errorMessage = text || errorMessage;
        }
        throw new Error(errorMessage);
      }

      try {
        return JSON.parse(text) as TResponse;
      } catch {
        return text;
      }
    },
    ...options,
  });
}
