# Redis Cache Core Evidence

이 문서는 Redis 도입 근거를 발표나 보고서에 바로 넣기 위한 핵심 요약본이다.

핵심 메시지는 세 가지다.

1. Redis cache-aside로 반복 forecast 조회를 cache hit로 전환했다.
2. cache stampede lock으로 cold cache 동시 요청의 중복 계산을 막았다.
3. AI packing recommendation은 동일 조건 요청에서 AI 호출을 1회로 줄여 멱등적인 응답 재사용을 보장했다.

## 1. 레디스 캐시 근거

### 간략 아키텍처

```mermaid
flowchart LR
    Client[Client] --> API[Forecast API]
    API --> Redis{Redis cache}
    Redis -- hit --> API
    Redis -- miss --> Service[Forecast service]
    Service --> DB[(MySQL)]
    DB --> Service
    Service --> Redis
    API --> Client
```

### 핵심 이미지 경로

```text
build/reports/redis-cache-grafana-cache-enabled/cache-hit-ratio-total.png
build/reports/redis-cache-grafana-cache-enabled/cache-event-totals.png
build/reports/redis-cache-grafana-cache-enabled/forecast-db-repository-calls-5m.png
build/reports/redis-cache-grafana-cache-enabled/forecast-api-latency.png
```

### 실험 결과

```text
hit=100
miss=1
write=1
```

### 설명

`/api/card/course/{courseId}/forecast` 응답에 Redis cache-aside를 적용했다. 첫 요청은 Redis에 값이 없으므로 `miss=1`로 기록되고, forecast 응답을 생성한 뒤 Redis에 JSON 응답을 저장하면서 `write=1`이 기록된다. 이후 동일 `courseId`, `startDateTime`, `altitudeCorrection` 조건의 반복 요청은 Redis에서 바로 응답을 읽기 때문에 `hit=100`으로 누적됐다.

이 결과는 Redis 캐시가 단순히 연결된 수준이 아니라 실제 API 응답 경로에서 동작한다는 근거다. cache event 흐름이 `miss -> write -> hit` 순서로 나타났고, 반복 요청 대부분이 Redis hit로 처리됐다.

`forecast-db-repository-calls-5m.png`는 cache hit 이후 DB repository 호출 증가가 제한되는지 확인하는 이미지다. Redis hit가 발생하면 forecast 계산에 필요한 하위 DB 조회를 다시 수행하지 않아도 되므로, 반복 조회 트래픽이 DB pressure로 직접 이어지는 것을 줄일 수 있다.

`forecast-api-latency.png`는 cache enabled 상태에서 반복 요청의 latency를 확인하는 이미지다. Redis hit 요청은 외부 계산과 DB 조회를 우회하므로, 같은 API 요청이라도 cache warm-up 이후 더 짧은 처리 경로를 탄다.

### 발표용 문장

```text
Forecast API는 첫 요청에서만 cache miss와 Redis write가 발생했고, 이후 동일 조건의 100회 요청은 Redis hit로 처리됐다. 즉 반복 forecast 조회는 DB 재조회가 아니라 Redis 응답 재사용 경로로 전환됐다.
```

## 2. 캐시 스탬피드 방어

### 간략 아키텍처

```mermaid
flowchart LR
    C1[Concurrent requests] --> API[Forecast API]
    API --> Cache{Redis cache}
    Cache -- cold miss --> Lock{Redis lock}
    Lock -- acquired --> Winner[One winner computes]
    Winner --> DB[(MySQL)]
    Winner --> Cache
    Lock -- wait --> Waiters[Other requests wait]
    Waiters --> Cache
    Cache -- hit after write --> API
    API --> C1
```

### 핵심 이미지 경로

```text
build/reports/redis-cache-grafana-stampede-lock/forecast-lock-event-totals.png
build/reports/redis-cache-grafana-stampede-lock/forecast-lock-events-5m.png
build/reports/redis-cache-grafana-stampede-lock/cache-event-totals.png
build/reports/redis-cache-grafana-stampede-lock/cache-hit-ratio-total.png
```

### 실험 결과

```text
hit=79
miss=10
write=1
lock_acquired=1
lock_wait=18
lock_fallback=0
lock_release=1
```

### 설명

cache stampede는 cache가 비어 있는 순간에 여러 요청이 동시에 들어와 모두 원본 계산과 DB 조회를 수행하는 문제다. Redis cache-aside만 적용하면 cold cache 동시 요청에서 여러 요청이 동시에 miss를 만나고, 같은 값을 중복 계산할 수 있다.

이를 막기 위해 forecast cache에 Redis 기반 lock을 추가했다. cold cache 동시 요청이 들어오면 단 하나의 요청만 lock을 획득하고 원본 forecast 계산과 Redis write를 수행한다. 나머지 요청은 직접 계산하지 않고 lock winner가 Redis에 값을 쓸 때까지 짧게 대기한 뒤 cache를 다시 확인한다.

실험 결과 `lock_acquired=1`은 원본 계산 권한을 얻은 요청이 하나뿐이었다는 의미다. `lock_wait=18`은 동시에 들어온 다른 요청들이 직접 계산하지 않고 대기 경로를 탔다는 의미다. `write=1`은 동시 요청 상황에서도 Redis write가 한 번만 발생했다는 뜻이다. 가장 중요한 값은 `lock_fallback=0`인데, 이는 lock 대기 중 cache를 얻지 못해 각자 원본 계산으로 빠진 요청이 없었다는 의미다.

따라서 stampede lock은 cold cache 순간의 중복 계산과 중복 DB pressure를 막는 방어 장치로 동작했다.

### 발표용 문장

```text
Cold cache에 동시 요청을 넣었을 때 lock 획득은 1회, Redis write도 1회만 발생했다. 나머지 요청은 lock wait 후 cache hit로 수렴했고 fallback은 0회였다. 즉 cache stampede 상황에서 중복 원본 계산을 막았다.
```

## 3. AI 호출 멱등 보장

### 간략 아키텍처

```mermaid
flowchart LR
    Client[Client] --> API[Packing recommendation API]
    API --> Key[Build deterministic cache key]
    Key --> Redis{Redis cache}
    Redis -- hit: same response --> API
    Redis -- miss --> AI[External AI provider]
    AI --> API
    API -- cache successful AI response --> Redis
    API --> Client
```

### 핵심 이미지 경로

```text
build/reports/redis-cache-grafana-ai-cache-disabled/ai-packing-events-5m.png
build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-events-5m.png
build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-cache-hit-ratio.png
build/reports/redis-cache-grafana-ai-cache-enabled/ai-packing-api-latency.png
```

### 실험 결과

AI cache disabled:

```text
ai_generate_attempt=14
ai_generate_success=14
cache_hit=0
cache_write=0
fallback=0
```

AI cache enabled:

```text
ai_generate_attempt=1
ai_generate_success=1
cache_miss=1
cache_write=1
cache_hit=13
fallback=0
```

### 설명

AI packing recommendation은 같은 산행 코스, 같은 날짜, 같은 시간대, 같은 고도 보정 조건이면 같은 forecast context를 기반으로 추천을 만든다. 이 경우 매 요청마다 외부 AI provider를 다시 호출하면 응답 지연과 호출 비용이 반복해서 발생하고, 생성형 응답 특성상 같은 조건에서도 문장이 조금씩 달라질 수 있다.

이를 줄이기 위해 AI packing recommendation 응답을 Redis에 저장했다. 캐시 key는 다음 구조다.

```text
ai-packing:{courseId}:{yyyyMMdd}:{timeBucket}:{altitudeCorrection}
```

실험은 동일 workload 14회 요청으로 진행했다. cache disabled 상태에서는 Redis read/write를 건너뛰므로 14회 요청이 모두 AI provider generate 경로를 탔다. 그 결과 `ai_generate_attempt=14`, `ai_generate_success=14`로 기록됐다.

cache enabled 상태에서는 첫 요청만 AI provider를 호출했다. 첫 요청에서 `cache_miss=1`, `ai_generate_attempt=1`, `ai_generate_success=1`, `cache_write=1`이 발생했고, 이후 13회 요청은 `cache_hit=13`으로 Redis 응답을 재사용했다.

여기서 말하는 멱등 보장은 같은 cache key에 대해 동일한 AI 추천 응답을 재사용한다는 의미다. 외부 AI 호출을 반복하지 않기 때문에 같은 조건의 사용자는 같은 추천 결과를 받으며, AI provider 지연과 비용도 반복 발생하지 않는다. 또한 fallback 응답은 캐시하지 않고 성공한 AI 응답만 저장하므로 실패 응답이 Redis에 오염되는 문제도 피했다.

### 발표용 문장

```text
동일한 14회 요청에서 AI cache disabled는 외부 AI 호출이 14회 발생했지만, cache enabled는 최초 1회만 AI를 호출하고 나머지 13회는 Redis hit로 처리됐다. 같은 forecast context에 대해 동일 추천 응답을 재사용하므로 AI 호출 비용, 지연, 응답 흔들림을 함께 줄였다.
```

## 최종 요약

| 근거 | 핵심 수치 | 의미 |
| --- | --- | --- |
| 레디스 캐시 근거 | `miss=1`, `write=1`, `hit=100` | 반복 forecast 조회가 Redis hit로 전환됨 |
| 캐시 스탬피드 | `lock_acquired=1`, `write=1`, `lock_fallback=0` | cold cache 동시 요청에서 중복 원본 계산 방지 |
| AI 호출 멱등 보장 | AI 호출 `14 -> 1`, `cache_hit=13` | 동일 조건 AI 추천을 Redis로 재사용 |

보고서에서는 이 세 장표 흐름으로 제시하면 된다.

1. Forecast cache hit ratio와 event totals로 Redis cache-aside 동작 증명
2. Stampede lock totals로 동시 요청 중복 계산 방어 증명
3. AI disabled/enabled events 비교로 AI 호출 최적화와 응답 재사용 증명
