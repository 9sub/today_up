const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';

export class ApiError extends Error {
  status: number;

  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

export async function apiRequest<TResponse = void>(
  method: 'GET' | 'POST' | 'PUT' | 'DELETE',
  url: string,
  { body, headers }: { body?: unknown; headers?: Record<string, string> } = {},
): Promise<TResponse> {
  const token = localStorage.getItem('accessToken') ?? sessionStorage.getItem('accessToken');
  const res = await fetch(`${API_BASE_URL}${url}`, {
    method,
    headers: {
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  if (!res.ok) throw new ApiError(errorMessage(text), res.status);
  return (text ? JSON.parse(text) : undefined) as TResponse;
}

function errorMessage(text: string) {
  try {
    return JSON.parse(text).message || '요청을 처리하지 못했습니다.';
  } catch {
    return '요청을 처리하지 못했습니다.';
  }
}
