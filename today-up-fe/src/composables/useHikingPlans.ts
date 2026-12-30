import { computed, type Ref } from 'vue';
import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/vue-query';
import type { HikingCandidateDraft, HikingPlan } from '../types/hikingTypes';
import { ApiError, apiRequest } from '../utils/apiRequest';
import { openedPlans } from '../utils/openedPlans';
import { validateAccessToken } from '../utils/utils';

// 친구가 고른 것이 새로고침 없이 보이도록 다시 묻는 간격. 창이 뒤로 가 있으면 묻지 않는다.
const REFRESH_MS = 10 * 1000;

const planKey = (linkToken: string) => ['hiking-plan', linkToken];
const planUrl = (linkToken: string) => `/api/hiking-plans/${encodeURIComponent(linkToken)}`;

// 로그인하지 않는 친구가 자기 선택을 바꿀 때 쓰는 값. 산행마다 따로 받고, 참여할 때 한 번만 준다.
const participantTokenKey = (linkToken: string) => `hikingParticipantToken:${linkToken}`;

function participantHeaders(linkToken: string): Record<string, string> {
  const token = localStorage.getItem(participantTokenKey(linkToken));
  return token ? { 'X-Participant-Token': token } : {};
}

const toRequest = ({ courseId, startAt }: HikingCandidateDraft) => ({ courseId, startAt });

// 없는 주소나 만료된 로그인은 다시 물어도 같다.
const isFinalError = (error: Error | null) => error instanceof ApiError && error.status < 500;
const retry = (failureCount: number, error: Error) => !isFinalError(error) && failureCount < 2;

const fetchPlan = (linkToken: string) =>
  apiRequest<HikingPlan>('GET', planUrl(linkToken), { headers: participantHeaders(linkToken) });

/** 내가 만든 산행(로그인했을 때)과 이 브라우저에서 링크로 열어 본 산행을 함께 돌려준다. */
export function useHikingPlanList() {
  const isLoggedIn = validateAccessToken();
  const mine = useQuery<HikingPlan[], Error>({
    queryKey: ['my-hiking-plans'],
    queryFn: () => apiRequest('GET', '/api/users/me/hiking-plans'),
    enabled: isLoggedIn,
    retry,
  });
  const opened = useQueries({
    queries: openedPlans().map((linkToken) => ({
      queryKey: planKey(linkToken),
      queryFn: () => fetchPlan(linkToken),
      retry,
    })),
  });

  return {
    isLoggedIn,
    plans: computed(() => {
      const myPlans = (isLoggedIn && mine.data.value) || [];
      const myLinks = new Set(myPlans.map(({ linkToken }) => linkToken));
      const openedPlanList = opened.value.flatMap(({ data }) => (data && !myLinks.has(data.linkToken) ? [data] : []));
      return [...myPlans, ...openedPlanList];
    }),
    isLoading: computed(() => mine.isLoading.value || opened.value.some(({ isLoading }) => isLoading)),
    // 없어진 산행은 알리지 않고 목록에서만 뺀다.
    error: computed(() =>
      mine.error.value ?? opened.value.find(({ error }) => error && !isFinalError(error))?.error ?? null),
  };
}

export function useHikingPlan(linkToken: Ref<string>) {
  return useQuery<HikingPlan, Error>({
    queryKey: computed(() => planKey(linkToken.value)),
    queryFn: () => fetchPlan(linkToken.value),
    retry,
    refetchInterval: ({ state }) => (isFinalError(state.error) ? false : REFRESH_MS),
  });
}

export function useCreateHikingPlan() {
  const queryClient = useQueryClient();
  return useMutation<HikingPlan, Error, { title: string; candidates: HikingCandidateDraft[] }>({
    mutationFn: ({ title, candidates }) =>
      apiRequest('POST', '/api/hiking-plans', { body: { title, candidates: candidates.map(toRequest) } }),
    onSuccess: (plan) => queryClient.setQueryData(planKey(plan.linkToken), plan),
  });
}

/** 산행 하나를 바꾸는 요청들. 실패해도 그 사이 바뀐 내용(예: 이미 확정됨)이 보이도록 끝나면 늘 다시 불러온다. */
export function useHikingPlanActions(linkToken: Ref<string>) {
  const queryClient = useQueryClient();
  const action = <TInput = void>(run: (url: string, input: TInput) => Promise<void>) =>
    useMutation<void, Error, TInput>({
      mutationFn: (input) => run(planUrl(linkToken.value), input),
      onSettled: () => queryClient.invalidateQueries({ queryKey: planKey(linkToken.value) }),
    });

  return {
    join: action<string>(async (url, name) => {
      const { participantToken } = await apiRequest<{ participantToken: string }>('POST', `${url}/participants`, {
        body: { name },
      });
      localStorage.setItem(participantTokenKey(linkToken.value), participantToken);
    }),
    vote: action<{ candidateId: number; canGo: boolean }>((url, { candidateId, canGo }) =>
      apiRequest(canGo ? 'PUT' : 'DELETE', `${url}/candidates/${candidateId}/vote`, {
        headers: participantHeaders(linkToken.value),
      })),
    addCandidate: action<HikingCandidateDraft>((url, candidate) =>
      apiRequest('POST', `${url}/candidates`, { body: toRequest(candidate) })),
    confirm: action<number>((url, candidateId) => apiRequest('PUT', `${url}/confirmation`, { body: { candidateId } })),
    cancelConfirmation: action((url) => apiRequest('DELETE', `${url}/confirmation`)),
  };
}
