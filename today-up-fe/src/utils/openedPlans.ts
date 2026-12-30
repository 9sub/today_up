const STORAGE_KEY = 'openedHikingPlans';
const MAX_PLANS = 20;

/** 이 브라우저에서 링크로 열어 본 산행. 로그인하지 않는 친구도 "함께 가기"에서 다시 찾을 수 있게 최근에 연 순서로 남긴다. */
export function openedPlans(): string[] {
  try {
    const linkTokens = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]');
    return Array.isArray(linkTokens) ? linkTokens : [];
  } catch {
    return [];
  }
}

export function rememberOpenedPlan(linkToken: string) {
  const others = openedPlans().filter((item) => item !== linkToken);
  localStorage.setItem(STORAGE_KEY, JSON.stringify([linkToken, ...others].slice(0, MAX_PLANS)));
}
