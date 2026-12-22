import http from 'k6/http';
import { check } from 'k6';

// 같은 코스 예보를 101번 요청한다: 첫 요청 1번, 하나씩 20번, 20명이 동시에 80번.
// 첫 요청 뒤 20초를 쉬어 Prometheus(15초마다 수집)가 시작값을 먼저 기록하게 한다.
export const options = {
  scenarios: {
    first: { executor: 'shared-iterations', vus: 1, iterations: 1 },
    sequential: { executor: 'shared-iterations', vus: 1, iterations: 20, startTime: '20s' },
    concurrent: { executor: 'shared-iterations', vus: 20, iterations: 80, startTime: '30s' },
  },
  summaryTrendStats: ['med', 'p(95)', 'max'],
};

export default function () {
  const res = http.get(`http://api:8080/api/card/course/${__ENV.COURSE_ID}/forecast?startDateTime=${__ENV.START}`);
  check(res, { 'status 200': (r) => r.status === 200 });
}
