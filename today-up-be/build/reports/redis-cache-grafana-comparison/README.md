# Redis Cache Grafana Comparison

이 문서는 forecast Redis cache 도입 전후와 stampede lock 적용 결과를 비교하기 위한 Grafana 캡처 정리 문서다.

실험은 모두 `today-up-be` 디렉터리에서 같은 workload 계열로 실행했다. 로컬 DB seed 상태에 따라 선택된 `courseId`는 실행마다 달라질 수 있지만, 스크립트가 현재 DB의 첫 course id를 자동 선택하고 동일한 API 패턴을 만든다.

## Experiment Sets

| Set | Redis cache | Stampede lock | Workload | Screenshot directory |
| --- | --- | --- | --- | --- |
| Baseline | off | off | `REQUESTS=80 CONCURRENCY=20 ./scripts/run-redis-cache-workload.sh` | `build/reports/redis-cache-grafana-baseline` |
| Cache enabled | on | off | `REQUESTS=80 CONCURRENCY=20 ./scripts/run-redis-cache-workload.sh` | `build/reports/redis-cache-grafana-cache-enabled` |
| Stampede lock | on | on | `REQUESTS=80 CONCURRENCY=40 ./scripts/run-redis-stampede-workload.sh` | `build/reports/redis-cache-grafana-stampede-lock` |

## Key Result Summary

| Set | hit | miss | write | lock_acquired | lock_wait | lock_fallback |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Baseline | 0 | 0 | 0 | 0 | 0 | 0 |
| Cache enabled | 100 | 1 | 1 | 0 | 0 | 0 |
| Stampede lock | 79 | 10 | 1 | 1 | 18 | 0 |

Baseline은 `REDIS_CACHE_ENABLED=false`로 실행했기 때문에 cache metric이 증가하지 않는 것이 정상이다. 이 세트는 캐시 미적용 상태에서 요청과 DB/MySQL 지표를 보는 기준점이다.

Cache enabled 세트는 첫 요청에서 `miss=1`, 응답 저장 후 `write=1`, 이후 반복 요청에서 `hit=100`이 기록됐다. 이 결과는 forecast API에 cache-aside가 붙었고, 동일 key 반복 조회가 Redis hit로 처리된다는 것을 보여준다.

Stampede lock 세트는 cold cache에 동시 요청을 넣은 결과다. `lock_acquired=1`은 단 하나의 요청만 원본 forecast 계산과 Redis write를 수행했다는 뜻이고, `lock_wait=18`은 다른 요청들이 lock winner의 cache write를 기다렸다는 뜻이다. `lock_fallback=0`이므로 lock 대기 중 cache를 얻지 못해 직접 계산으로 빠진 요청은 없었다.

## Baseline Images

### Forecast Request Total

Path: `build/reports/redis-cache-grafana-baseline/forecast-request-total.png`

캐시를 끈 상태에서도 workload 요청이 API로 들어왔는지 확인하는 기준 이미지다. 이후 cache-enabled 결과와 latency, repository call, MySQL command 증가 패턴을 비교할 때 기준점으로 사용한다.

### Forecast API Latency

Path: `build/reports/redis-cache-grafana-baseline/forecast-api-latency.png`

Redis cache가 없는 상태의 forecast endpoint latency다. 반복 요청이 모두 애플리케이션 계산과 하위 저장소 조회 경로를 타기 때문에 cache-enabled 세트보다 높은 지연 또는 더 넓은 분포가 나타나는지 비교한다.

### Forecast DB Repository Calls 5m

Path: `build/reports/redis-cache-grafana-baseline/forecast-db-repository-calls-5m.png`

cache miss 우회가 없으므로 반복 요청마다 repository 호출이 계속 증가하는지 확인한다. Redis 도입 효과를 설명할 때 가장 직접적인 DB pressure 기준 이미지다.

### MySQL Commands 5m

Path: `build/reports/redis-cache-grafana-baseline/mysql-commands-5m.png`

repository 호출이 실제 MySQL command 증가로 이어지는지 확인한다. cache-enabled 세트에서 반복 요청 구간의 MySQL 증가가 완만해지면 Redis가 DB 부하를 줄였다는 근거로 사용할 수 있다.

## Cache Enabled Images

### Cache Hit Ratio Total

Path: `build/reports/redis-cache-grafana-cache-enabled/cache-hit-ratio-total.png`

첫 요청은 miss이고 이후 요청은 hit로 처리되는지 보여준다. 이번 실행에서는 `hit=100`, `miss=1`로 반복 조회 대부분이 Redis에서 끝났다.

### Cache Event Totals

Path: `build/reports/redis-cache-grafana-cache-enabled/cache-event-totals.png`

cache-aside 흐름이 `miss -> write -> hit` 순서로 관측되는지 확인한다. 이번 결과는 `miss=1`, `write=1`, `hit=100`이라 forecast 응답 JSON이 Redis에 저장되고 재사용되는 구조가 정상 동작했다.

### Forecast API Latency

Path: `build/reports/redis-cache-grafana-cache-enabled/forecast-api-latency.png`

cache warm-up 이후 Redis hit 요청의 응답 지연을 확인한다. baseline latency와 함께 배치하면 캐시 도입으로 반복 조회의 API 처리 시간이 줄어드는지 설명하기 좋다.

### Forecast DB Repository Calls 5m

Path: `build/reports/redis-cache-grafana-cache-enabled/forecast-db-repository-calls-5m.png`

cache miss/write 이후 hit 구간에서 repository 호출 증가가 제한되는지 확인한다. Redis cache-aside가 DB query pressure를 줄인다는 발표 근거로 사용한다.

## Stampede Lock Images

### Forecast Lock Event Totals

Path: `build/reports/redis-cache-grafana-stampede-lock/forecast-lock-event-totals.png`

cold cache 동시 요청에서 lock winner와 waiters가 분리되는지 보여준다. 이번 결과는 `lock_acquired=1`, `lock_wait=18`, `lock_fallback=0`, `lock_release=1`로, 한 요청만 계산을 수행하고 나머지는 cache write를 기다리는 형태가 관측됐다.

### Forecast Lock Events 5m

Path: `build/reports/redis-cache-grafana-stampede-lock/forecast-lock-events-5m.png`

lock 이벤트가 cold cache 동시 요청 시점에 집중적으로 발생하는지 확인한다. stampede 방어 기능 설명에서는 이 이미지와 lock total 이미지를 함께 사용하면 된다.

### Cache Event Totals

Path: `build/reports/redis-cache-grafana-stampede-lock/cache-event-totals.png`

동시 요청 상황에서도 `write=1`로 유지되는지가 핵심이다. write가 1회만 기록되면 stampede lock이 중복 원본 계산과 중복 Redis write를 억제했다는 의미다.

### Cache Hit Ratio Total

Path: `build/reports/redis-cache-grafana-stampede-lock/cache-hit-ratio-total.png`

stampede lock workload의 전체 hit ratio를 보여준다. cold cache에 동시에 접근한 일부 요청은 miss와 lock wait로 기록되지만, lock winner의 write 이후 나머지 요청은 hit로 수렴해야 한다.

## Recommended Report Flow

1. Baseline 이미지로 캐시 없는 반복 조회의 요청, DB repository call, MySQL command, latency를 먼저 제시한다.
2. Cache enabled 이미지로 `miss=1`, `write=1`, `hit=100`을 보여주고 cache-aside 동작을 설명한다.
3. 같은 구간의 repository call과 MySQL command를 비교해 DB 부하 감소 근거를 붙인다.
4. Stampede lock 이미지로 cold cache 동시 요청에서 `lock_acquired=1`, `lock_wait>0`, `lock_fallback=0`이 나온 것을 제시한다.
5. AI packing cache 결과는 `build/reports/redis-cache-grafana/README.md`의 AI 섹션과 함께 사용해 Redis가 외부 AI 호출 반복을 줄이는 방향까지 확장 설명한다.

## Caveats

- baseline은 cache counter가 0인 것이 정상이다. cache disabled 상태에서는 `hit`, `miss`, `write` 계측 경로 자체를 타지 않는다.
- 로컬 DB seed와 컨테이너 재생성 시점에 따라 course id와 DB 내부 row 수가 달라질 수 있다.
- `build/` 하위 결과물은 로컬 산출물이다. Git에 포함하려면 ignore 정책을 별도로 조정해야 한다.
- AI provider 직접 호출 수는 현재 `todayup_ai_packing_events_total{result="ai_generate_attempt"}`와 `ai_generate_success`로 확인한다. HTTP client 수준의 provider label 패널은 아직 별도 개선 항목이다.
