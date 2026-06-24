# AI Packing Redis Cache Comparison

이 문서는 AI packing recommendation Redis cache를 끈 경우와 켠 경우를 비교한 Grafana 캡처 결과다.

두 실험은 같은 workload로 실행했다.

```bash
REQUESTS=8 CONCURRENCY=2 ./scripts/run-ai-packing-cache-workload.sh
```

workload는 총 14회 요청을 만든다.

- warm-up 1회
- sequential repeated request 5회
- concurrent repeated request 8회

## Experiment Sets

| Set | AI cache | Command | Screenshot directory |
| --- | --- | --- | --- |
| Disabled | off | `AI_PACKING_CACHE_ENABLED=false REDIS_CACHE_ENABLED=true REDIS_STAMPEDE_LOCK_ENABLED=false docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build api grafana` | `build/reports/redis-cache-grafana-ai-cache-disabled` |
| Enabled | on | `AI_PACKING_CACHE_ENABLED=true REDIS_CACHE_ENABLED=true REDIS_STAMPEDE_LOCK_ENABLED=false docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build api grafana` | `build/reports/redis-cache-grafana-ai-cache-enabled` |

## Key Result Summary

| Set | ai_generate_attempt | ai_generate_success | cache_miss | cache_write | cache_hit | fallback |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Disabled | 14 | 14 | 0 | 0 | 0 | 0 |
| Enabled | 1 | 1 | 1 | 1 | 13 | 0 |

Disabled 결과는 Redis read/write를 완전히 건너뛰기 때문에 cache counter가 증가하지 않는다. 14개 요청 모두 AI provider generate 경로를 탔고, `ai_generate_attempt=14`, `ai_generate_success=14`로 기록됐다.

Enabled 결과는 첫 요청에서만 `cache_miss=1`, `ai_generate_attempt=1`, `ai_generate_success=1`, `cache_write=1`이 발생했다. 이후 동일 key 13개 요청은 `cache_hit=13`으로 처리됐다.

## Main Images

### AI Packing Events 5m

Disabled path: `build/reports/redis-cache-grafana-ai-cache-disabled/ai-packing-events-5m.png`

Enabled path: `build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-events-5m.png`

AI cache 비교에서 가장 중요한 이미지다. disabled에서는 `ai_generate_attempt`와 `ai_generate_success`가 요청 수만큼 증가하고, enabled에서는 최초 1회만 증가한 뒤 `cache_hit`가 증가해야 한다.

### AI Packing Cache Hit Ratio

Disabled path: `build/reports/redis-cache-grafana-ai-cache-disabled/ai-packing-cache-hit-ratio.png`

Enabled path: `build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-cache-hit-ratio.png`

enabled 세트에서 hit ratio가 높게 나오면 동일 course/date/time bucket 요청이 Redis로 재사용됐다는 뜻이다. 이번 실행은 14회 중 13회가 hit라 약 92.9% 수준이다.

### AI Packing API Latency

Disabled path: `build/reports/redis-cache-grafana-ai-cache-disabled/ai-packing-api-latency.png`

Enabled path: `build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-api-latency.png`

disabled는 모든 요청이 AI provider 왕복 시간을 포함한다. enabled는 첫 요청 이후 Redis read만 수행하므로 반복 요청 latency가 크게 낮아지는지 설명하는 이미지로 사용한다.

### AI Packing Request Total

Disabled path: `build/reports/redis-cache-grafana-ai-cache-disabled/ai-packing-request-total.png`

Enabled path: `build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-request-total.png`

두 실험 모두 동일한 요청 수가 들어갔는지 확인하는 기준 이미지다. 요청량이 같은 상태에서 AI generate count가 `14 -> 1`로 줄어드는 것을 보여줘야 비교가 설득력 있다.

## Interpretation

이번 결과는 AI packing recommendation에서 Redis cache가 외부 AI 호출을 14회에서 1회로 줄였다는 것을 보여준다. 같은 forecast context에 대한 추천 응답은 Redis에 저장되고, 이후 동일 key 요청은 AI provider를 다시 호출하지 않는다.

발표에서는 다음 문장으로 정리하면 된다.

```text
동일한 14회 요청 기준, AI packing cache disabled에서는 외부 AI 생성이 14회 발생했지만, cache enabled에서는 최초 1회만 AI를 호출하고 나머지 13회는 Redis hit로 처리됐다. 따라서 Redis cache는 AI 응답 지연과 외부 호출 비용을 동시에 줄이는 최적화 지점이다.
```

## Caveats

- `AI_PACKING_CACHE_ENABLED=false`는 AI cache read/write만 끈다. Redis 컨테이너 자체와 forecast Redis cache 설정은 별개다.
- 실험 재실행 시 로컬 DB seed 상태 때문에 `courseId`는 달라질 수 있다.
- AI provider 응답 시간이 네트워크 상태에 영향을 받으므로 latency 이미지는 절대값보다 disabled/enabled 패턴 비교가 중요하다.
