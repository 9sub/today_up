# Redis Cache and AI Call Optimization Work Plan

## Goal

Redis 도입 효과를 forecast API 캐시와 AI packing recommendation 캐시 관점에서 정리하고, Grafana 캡처와 설명 문서를 함께 산출한다.

핵심 목표는 다음과 같다.

- forecast API 반복 조회에서 Redis cache-aside가 동작하는지 증명한다.
- Redis cache hit가 DB repository 호출과 응답 지연을 줄이는지 확인한다.
- AI packing recommendation에서 Redis가 외부 AI 호출 반복을 줄일 수 있음을 문서화한다.
- Grafana 캡처 이미지를 생성하고, 각 이미지의 해석을 `build/reports/redis-cache-grafana/README.md`에 정리한다.

## Target Documents

작업 대상 문서는 다음 두 개다.

```text
REDIS_CACHE_EXPERIMENT_PLAN.md
build/reports/redis-cache-grafana/README.md
```

`REDIS_CACHE_EXPERIMENT_PLAN.md`는 Redis 도입 목적, 설계, 실험 방법, AI 호출 최적화 근거를 정리하는 상위 문서다.

`build/reports/redis-cache-grafana/README.md`는 실제 Grafana 캡처 이미지별 해석을 정리하는 결과 문서다.

## Current Redis Cache Scope

현재 Redis 캐시 적용 범위는 두 가지다.

### 1. Course Forecast Response Cache

대상 API:

```text
GET /api/card/course/{courseId}/forecast?startDateTime={dateTime}&altitudeCorrection={true|false}
```

캐시 key:

```text
course-forecast:{courseId}:{startDateTime}:{altitudeCorrection}
```

목적:

- 반복 forecast 조회의 DB query pressure 감소
- API 응답 생성 비용 감소
- 응답 latency 감소
- Grafana로 hit, miss, write, DB repository calls 확인

### 2. AI Packing Recommendation Cache

대상 API:

```text
GET /api/card/course/{courseId}/packing-recommendation?startDateTime={dateTime}&altitudeCorrection={true|false}
```

캐시 key:

```text
ai-packing:{courseId}:{yyyyMMdd}:{timeBucket}:{altitudeCorrection}
```

목적:

- 반복 AI recommendation 요청에서 외부 AI API 호출 수 감소
- AI provider latency로 인한 tail latency 감소
- token/request 기반 AI 비용 감소
- 동일 forecast context에 대한 응답 안정성 확보

## Implementation Checklist

### Forecast Redis Cache

- [x] Redis service를 `docker-compose.dev.yml`에 구성한다.
- [x] `app-api`에 Spring Data Redis dependency를 추가한다.
- [x] Redis host/port 설정을 `application.yaml`에 추가한다.
- [x] forecast 응답 JSON Redis cache service를 구현한다.
- [x] `/api/card/course/{courseId}/forecast`에 cache-aside 로직을 적용한다.
- [x] `REDIS_CACHE_ENABLED`, `REDIS_STAMPEDE_LOCK_ENABLED`, `REDIS_CACHE_TTL_SECONDS` 설정을 추가한다.
- [x] cache hit/miss/write/error Micrometer counter를 추가한다.
- [x] stampede lock 실제 동작을 구현한다.
- [x] lock acquired/wait/fallback/release counter를 추가한다.

### AI Packing Recommendation Redis Cache

- [x] Redis를 사용해 AI packing recommendation 응답을 캐시한다.
- [x] `ai-packing:{courseId}:{yyyyMMdd}:{timeBucket}:{altitudeCorrection}` key를 사용한다.
- [x] `AI_PACKING_CACHE_TTL`로 TTL을 제어한다.
- [x] 성공한 AI 응답만 캐시한다.
- [x] AI cache hit/miss/write 전용 Micrometer counter를 추가한다.
- [x] AI generate attempt/success/fallback/error counter를 추가한다.
- [ ] AI external call count를 Grafana에서 직접 비교할 수 있도록 HTTP client metric label을 확인한다.
- [x] AI cache enabled 상태에서 반복 요청 실험을 수행한다.
- [x] `AI_PACKING_CACHE_ENABLED` 설정을 추가한다.
- [x] AI cache disabled/enabled 비교 실험을 분리 수행한다.

## Grafana Experiment Plan

### Start Dev Stack

`today-up-be` 디렉터리에서 실행한다.

```bash
REDIS_CACHE_ENABLED=true docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build
```

Grafana 접속:

```text
http://localhost:13000
```

기본 계정:

```text
admin / admin
```

Dashboard:

```text
Today Up / Redis Cache Experiment
```

### Run Forecast Cache Workload

기본값은 현재 로컬 DB의 첫 course id를 자동 조회한다.

```bash
./scripts/run-redis-cache-workload.sh
```

필요하면 요청 수와 동시성을 조정한다.

```bash
REQUESTS=200 CONCURRENCY=50 ./scripts/run-redis-cache-workload.sh
```

이 workload는 다음 흐름을 만든다.

- Redis FLUSHDB
- 첫 요청으로 cache miss 발생
- forecast 응답 생성 후 Redis write 발생
- 반복 요청으로 cache hit 증가
- Prometheus scrape 대기

### Run AI Packing Cache Workload

AI packing recommendation 캐시 지표는 별도 workload로 만든다.

```bash
./scripts/run-ai-packing-cache-workload.sh
```

필요하면 요청 수와 동시성을 조정한다.

```bash
REQUESTS=50 CONCURRENCY=10 ./scripts/run-ai-packing-cache-workload.sh
```

이 workload는 다음 흐름을 만든다.

- Redis FLUSHDB
- 첫 요청으로 AI packing cache miss 발생
- AI API key가 있으면 AI generate attempt/success 후 cache write 발생
- AI API key가 없거나 AI 호출이 실패하면 fallback counter 증가
- 동일 key 반복 요청으로 cache hit 또는 fallback 반복 여부 확인
- Prometheus scrape 대기

AI cache만 끄고 비교하려면 다음 설정으로 API를 재기동한다.

```bash
AI_PACKING_CACHE_ENABLED=false REDIS_CACHE_ENABLED=true REDIS_STAMPEDE_LOCK_ENABLED=false docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build api grafana
```

AI cache를 켜고 비교하려면 다음 설정으로 API를 재기동한다.

```bash
AI_PACKING_CACHE_ENABLED=true REDIS_CACHE_ENABLED=true REDIS_STAMPEDE_LOCK_ENABLED=false docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build api grafana
```

### Capture Grafana Screenshots

```bash
./scripts/capture-redis-cache-grafana.sh
```

출력 위치:

```text
build/reports/redis-cache-grafana
```

생성 대상 이미지:

```text
cache-event-totals.png
cache-events-5m.png
cache-hit-ratio-total.png
forecast-api-latency.png
forecast-avg-latency-5m.png
forecast-db-repository-calls-5m.png
forecast-request-total.png
mysql-commands-5m.png
forecast-lock-event-totals.png
forecast-lock-events-5m.png
ai-packing-request-total.png
ai-packing-cache-hit-ratio.png
ai-packing-events-5m.png
ai-packing-api-latency.png
```

## Grafana README Writing Plan

Grafana 캡처 후 다음 문서를 작성하거나 갱신한다.

```text
build/reports/redis-cache-grafana/README.md
```

각 이미지마다 아래 내용을 포함한다.

- 이미지가 보여주는 metric의 의미
- Redis cache-aside 흐름에서 해당 metric이 중요한 이유
- 현재 캡처 값 또는 패턴 해석
- 발표나 보고서에서 사용할 수 있는 설명 문장
- baseline 비교 시 주의할 점

현재 README에 포함해야 할 섹션은 다음과 같다.

```text
Cache Hit Ratio Total
Cache Event Totals
Cache Events 5m
Forecast API Latency
Forecast Average Latency 5m
Forecast DB Repository Calls 5m
Forecast Request Total
MySQL Commands 5m
Forecast Lock Event Totals
Forecast Lock Events 5m
AI Packing Request Total
AI Packing Cache Hit Ratio
AI Packing Events 5m
AI Packing API Latency
Recommended Presentation Flow
Current Experiment Caveats
```

## Result Interpretation Checklist

forecast cache 실험 결과를 해석할 때 아래 항목을 확인한다.

- [x] `cache-event-totals.png`에서 `miss` 이후 `write`, 이후 다수 `hit`가 보이는가?
- [x] `cache-hit-ratio-total.png`에서 반복 요청 후 hit ratio가 충분히 높게 나오는가?
- [x] `forecast-request-total.png`에서 workload 요청이 실제 API에 들어갔는가?
- [ ] `forecast-db-repository-calls-5m.png`에서 cache hit 구간에 DB repository call 증가가 제한되는가?
- [ ] `forecast-api-latency.png`에서 cache-enabled 구간 latency가 baseline보다 낮아지는가?
- [ ] `mysql-commands-5m.png`에서 반복 조회 중 MySQL select 증가가 완만해지는가?
- [x] `forecast-lock-event-totals.png`에서 lock acquired가 1회, lock wait가 다수, lock fallback이 0에 가깝게 나오는가?
- [x] `forecast-lock-events-5m.png`에서 cold-cache 동시 요청 시점에 lock wait가 집중적으로 발생하는가?

AI cache 실험 결과를 해석할 때 아래 항목을 확인한다.

- [x] 첫 요청에서 AI provider call이 발생하는가?
- [x] 성공한 AI 응답이 Redis에 저장되는가?
- [x] 동일 key 반복 요청에서 AI provider call이 증가하지 않는가?
- [x] repeated request latency가 cache warm-up 이후 감소하는가?
- [x] fallback/static response가 AI cache로 오염되지 않는가?

## Baseline Comparison Plan

더 설득력 있는 결과를 만들려면 baseline과 cache-enabled를 같은 조건으로 비교한다.

### Baseline

```bash
REDIS_CACHE_ENABLED=false REDIS_STAMPEDE_LOCK_ENABLED=false docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build
REQUESTS=200 CONCURRENCY=50 FLUSH_REDIS=false ./scripts/run-redis-cache-workload.sh
./scripts/capture-redis-cache-grafana.sh
```

캡처 결과는 별도 디렉터리로 보관한다.

```bash
OUT_DIR=build/reports/redis-cache-grafana-baseline ./scripts/capture-redis-cache-grafana.sh
```

### Cache Enabled

```bash
REDIS_CACHE_ENABLED=true REDIS_STAMPEDE_LOCK_ENABLED=false docker compose --env-file ../.env -f docker-compose.dev.yml up -d --build
REQUESTS=200 CONCURRENCY=50 ./scripts/run-redis-cache-workload.sh
OUT_DIR=build/reports/redis-cache-grafana-cache-enabled ./scripts/capture-redis-cache-grafana.sh
```

### Captured Comparison Result

현재 로컬에서 다음 세트의 Grafana 캡처를 생성했다.

```text
build/reports/redis-cache-grafana-baseline
build/reports/redis-cache-grafana-cache-enabled
build/reports/redis-cache-grafana-stampede-lock
build/reports/redis-cache-grafana-comparison/README.md
```

핵심 counter 결과는 다음과 같다.

| Set | hit | miss | write | lock_acquired | lock_wait | lock_fallback |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Baseline | 0 | 0 | 0 | 0 | 0 | 0 |
| Cache enabled | 100 | 1 | 1 | 0 | 0 | 0 |
| Stampede lock | 79 | 10 | 1 | 1 | 18 | 0 |
 
cache enabled 결과는 반복 forecast 조회가 Redis hit로 전환되는 것을 보여준다. stampede lock 결과는 cold cache 동시 요청에서 하나의 요청만 lock을 잡고 원본 계산 및 write를 수행하며, 나머지 요청은 Redis write를 기다린 뒤 cache hit로 수렴한다는 것을 보여준다.

### Captured AI Cache Comparison Result

현재 로컬에서 다음 AI cache 비교 캡처를 생성했다.

```text
build/reports/redis-cache-grafana-ai-cache-disabled
build/reports/redis-cache-grafana-ai-cache-enabled
build/reports/redis-cache-grafana-ai-comparison/README.md
```

동일 workload `REQUESTS=8 CONCURRENCY=2` 기준 핵심 counter 결과는 다음과 같다.

| Set | ai_generate_attempt | ai_generate_success | cache_miss | cache_write | cache_hit | fallback |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| AI cache disabled | 14 | 14 | 0 | 0 | 0 | 0 |
| AI cache enabled | 1 | 1 | 1 | 1 | 13 | 0 |

AI cache disabled에서는 14회 요청이 모두 AI provider generate 경로를 탔다. AI cache enabled에서는 최초 1회만 AI provider를 호출하고, 이후 13회는 Redis hit로 처리됐다.

### Compare

비교할 핵심 지표:

- forecast average latency
- forecast p95 latency
- cache hit ratio
- DB repository calls
- MySQL commands
- AI external call count, if AI experiment is included

## Remaining Work

아직 남은 작업은 다음과 같다.

- [x] forecast cache stampede lock 구현
- [x] lock 관련 Grafana panel 추가
- [x] AI packing recommendation cache counter 추가
- [x] AI packing recommendation Grafana panel 추가
- [ ] AI external call count를 명확히 보여주는 Grafana panel 추가
- [x] baseline/cache-enabled 결과를 분리 저장
- [x] stampede-lock 결과를 분리 저장
- [x] AI cache disabled/enabled 결과를 분리 저장
- [x] 최종 발표용 결과 표 작성

## Final Deliverables

최종 산출물은 다음 파일과 디렉터리다.

```text
REDIS_CACHE_EXPERIMENT_PLAN.md
REDIS_CACHE_AI_OPTIMIZATION_WORK_PLAN.md
build/reports/redis-cache-grafana/README.md
build/reports/redis-cache-grafana/*.png
build/reports/redis-cache-grafana-baseline/*.png
build/reports/redis-cache-grafana-cache-enabled/*.png
build/reports/redis-cache-grafana-stampede-lock/*.png
build/reports/redis-cache-grafana-comparison/README.md
build/reports/redis-cache-grafana-ai-cache-disabled/*.png
build/reports/redis-cache-grafana-ai-cache-enabled/*.png
build/reports/redis-cache-grafana-ai-comparison/README.md
```

발표나 보고서에는 다음 흐름으로 정리한다.

1. Redis 도입 배경: 반복 조회, DB 부하, AI 호출 비용
2. forecast cache-aside 설계
3. AI packing recommendation cache 설계
4. Grafana 실험 결과
5. cache hit ratio와 DB repository call 감소 해석
6. AI 호출 최적화 기대 효과
7. 남은 개선점: AI HTTP client/provider label 기반 외부 호출 수 패널, AI cache disabled/enabled 분리 비교
