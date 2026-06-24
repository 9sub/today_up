11# Redis Cache Experiment Screenshots

이 문서는 `/api/card/course/{courseId}/forecast` 응답에 Redis cache-aside를 적용한 뒤 Grafana에서 캡처한 패널별 해석이다.

실험 workload는 동일한 course forecast URL을 반복 호출하는 방식으로 구성했다. 첫 요청은 Redis에 값이 없기 때문에 cache miss가 발생하고, 애플리케이션은 기존 DB 조회와 응답 생성 로직을 수행한 뒤 결과 JSON을 Redis에 저장한다. 이후 같은 key로 들어오는 요청은 DB 조회 없이 Redis에 저장된 JSON을 읽어 응답한다.

현재 캡처의 핵심 흐름은 다음과 같다.

- 첫 요청 구간: cache miss 발생
- 응답 생성 완료 후: Redis write 발생
- 반복 조회 구간: cache hit 증가
- 결과적으로: 반복 요청 대부분이 Redis에서 처리됨

## Cache Hit Ratio Total

반복 조회에서 Redis 캐시가 실제 응답에 사용된 비율을 보여준다.

이 값은 전체 cache read 시도 중 `hit / (hit + miss)` 비율이다. cache-aside 구조에서는 첫 요청이 miss가 되는 것이 정상이고, 그 miss 이후 Redis에 값이 저장되면 동일 key 요청은 hit로 바뀐다. 따라서 동일 URL을 여러 번 호출할수록 hit ratio는 점점 높아진다.

현재 캡처에서는 hit ratio가 약 92.6%로 나타난다. 이는 실험 중 대부분의 forecast 요청이 DB 조회까지 내려가지 않고 Redis에 저장된 JSON 응답을 바로 사용했다는 뜻이다. 발표에서는 “첫 요청은 계산/DB 조회가 필요하지만, 이후 반복 조회는 Redis hit로 처리되어 서버와 DB 부하를 줄인다”는 근거 자료로 사용할 수 있다.

Image: `build/reports/redis-cache-grafana/cache-hit-ratio-total.png`

## Cache Event Totals

course forecast 캐시에서 발생한 누적 이벤트 수를 보여준다.

각 항목의 의미는 다음과 같다.

- `miss`: Redis에 key가 없어서 기존 forecast 생성 로직으로 내려간 횟수
- `write`: 생성한 forecast 응답 JSON을 Redis에 저장한 횟수
- `hit`: Redis에 저장된 JSON을 읽어서 바로 응답한 횟수
- `read_error`: Redis read 또는 JSON 역직렬화 실패 횟수
- `write_error`: Redis write 또는 JSON 직렬화 실패 횟수

현재 캡처에서는 `hit`가 가장 크게 나타나고, `write`는 1회만 발생한다. 이는 같은 courseId, startDateTime, altitudeCorrection 조합에 대해 한 번만 캐시를 채우고 이후 요청은 Redis hit로 처리했다는 의미다.

`read_error`와 `write_error`가 0인 것도 중요하다. Redis 연결, JSON 직렬화/역직렬화, TTL 저장 과정에서 오류 없이 캐시가 동작했다는 것을 보여준다.

Image: `build/reports/redis-cache-grafana/cache-event-totals.png`

## Cache Events 5m

최근 5분 동안 발생한 캐시 이벤트 변화를 시간 흐름으로 보여준다.

누적 총합 패널은 최종 결과를 보기 좋지만, 이 패널은 cache-aside 동작 순서를 확인하는 데 더 적합하다. 정상적인 흐름은 다음과 같다.

1. workload 시작 시 Redis에 값이 없어서 `miss`가 발생한다.
2. 애플리케이션이 DB 조회와 forecast 응답 생성을 수행한다.
3. 생성된 응답이 Redis에 저장되면서 `write`가 발생한다.
4. 이후 같은 key 요청이 반복되면 `hit`가 빠르게 증가한다.

현재 캡처는 이 흐름을 보여준다. 특히 `hit` 증가가 workload 구간에 집중되어 있으면, 반복 요청이 실제로 Redis 캐시를 사용했다는 것을 시각적으로 설명하기 쉽다.

Image: `build/reports/redis-cache-grafana/cache-events-5m.png`

## Forecast API Latency

`/api/card/course/{courseId}/forecast` 엔드포인트의 평균 응답 시간과 p95 응답 시간을 시간 흐름으로 보여준다.

평균 응답 시간은 전체적인 체감 속도를 보기 좋고, p95는 느린 요청이 얼마나 줄었는지 확인할 때 유용하다. Redis cache-aside의 기대 효과는 반복 조회에서 응답 생성 로직과 DB 조회를 생략하는 것이므로, cache hit가 늘어나는 구간에서 latency가 낮아지는지 확인하면 된다.

단, 이 패널은 단일 캡처만으로 “몇 배 빨라졌다”를 말하기보다는 baseline 캡처와 비교할 때 의미가 커진다. baseline은 `REDIS_CACHE_ENABLED=false`로 같은 workload를 실행한 결과이고, cache-enabled는 `REDIS_CACHE_ENABLED=true`로 실행한 결과다. 두 캡처를 비교하면 Redis 적용 전후 응답 지연 차이를 설명할 수 있다.

현재 캡처는 cache-enabled 상태의 지연시간 근거로 사용할 수 있다.

Image: `build/reports/redis-cache-grafana/forecast-api-latency.png`

## Forecast Average Latency 5m

최근 5분 기준 forecast API 평균 응답 시간을 단일 값으로 요약해서 보여준다.

상세 그래프보다 숫자 하나로 설명하기 쉬운 패널이다. 발표나 보고서에서는 “캐시 적용 후 최근 5분 평균 응답 시간”을 보여주는 요약 지표로 쓰기 좋다.

이 값은 단독으로 보기보다 다음과 같이 비교할 때 의미가 크다.

- baseline 평균 응답 시간: Redis cache disabled
- cache-enabled 평균 응답 시간: Redis cache enabled
- 차이: 반복 조회에서 Redis hit가 늘어나면서 평균 응답 시간이 줄었는지 확인

현재 캡처는 cache-enabled workload 실행 직후의 평균 응답 시간이다.

Image: `build/reports/redis-cache-grafana/forecast-avg-latency-5m.png`

## Forecast DB Repository Calls 5m

forecast 응답 생성에 필요한 JPA repository 호출 수를 최근 5분 기준으로 보여준다.

Redis 캐시 실험에서 이 패널은 latency만큼 중요하다. 캐시를 쓰는 목적이 단순히 응답 시간을 줄이는 것뿐 아니라 DB 조회 부담을 낮추는 것이기 때문이다.

forecast 응답을 새로 생성할 때는 보통 다음 조회가 필요하다.

- `CourseJpaRepository.findById`
- `CoursePointJpaRepository.findAllByCourseEntityIdOrderByIdAsc`
- `ForecastJpaRepository.findAllByGridEntityIdInAndTypeOrderByDateTimeAsc`
- `DailyTemperatureJpaRepository.findFirstByGridEntityIdAndDate`
- `SunTimeJpaRepository.findFirstByMountainEntityIdAndDate`

cache miss에서는 이런 repository 호출이 발생한다. 반대로 cache hit에서는 Redis에 저장된 JSON을 바로 반환하므로 위 repository 호출이 증가하지 않아야 한다.

현재 캡처는 workload 중 DB repository 호출이 어느 시점에 발생했는지 보여준다. cache hit가 많은데 repository 호출이 크게 늘지 않는다면, Redis가 DB 조회를 효과적으로 줄였다는 근거로 사용할 수 있다.

Image: `build/reports/redis-cache-grafana/forecast-db-repository-calls-5m.png`

## Forecast Request Total

forecast API에 들어온 누적 요청 수를 보여준다.

이 패널은 캐시 효과를 직접 보여주는 패널은 아니지만, 실험 workload가 실제로 API에 들어갔는지 확인하는 기준점이다. 예를 들어 cache hit가 많이 발생했더라도 API 요청 수가 너무 적으면 실험 규모가 부족할 수 있다.

이 값은 `Cache Event Totals`와 함께 보면 좋다. 전체 forecast 요청 수가 증가하는 동안 cache miss와 write는 적게 발생하고, hit가 대부분을 차지한다면 반복 조회 캐시가 의도대로 동작한 것이다.

현재 실험에서는 동일 forecast URL을 반복 호출했기 때문에 forecast request total이 증가하고, 그중 대부분이 cache hit로 이어지는 흐름을 확인할 수 있다.

Image: `build/reports/redis-cache-grafana/forecast-request-total.png`

## MySQL Commands 5m

최근 5분 동안 MySQL에서 실행된 주요 command 수를 보여준다.

이 패널은 애플리케이션 repository 호출보다 더 낮은 레벨에서 MySQL 전체 명령 증가량을 확인한다. forecast cache hit가 늘어나면 같은 forecast 요청이 반복되어도 MySQL `select` 증가가 완만해야 한다.

다만 MySQL command는 애플리케이션 전체 DB 활동을 포함한다. 따라서 worker, seed, 다른 API 요청이 동시에 실행 중이면 forecast 캐시 효과만 분리해서 보기는 어렵다. 가장 깔끔한 비교를 위해서는 다음 순서가 좋다.

1. dev stack이 안정화된 뒤 다른 요청을 최소화한다.
2. baseline workload를 실행한다.
3. MySQL commands 캡처를 저장한다.
4. Redis cache enabled workload를 실행한다.
5. 같은 패널을 다시 캡처한다.

현재 캡처는 Redis cache enabled workload 중 MySQL command 증가량을 확인하는 보조 자료로 사용할 수 있다.

Image: `build/reports/redis-cache-grafana/mysql-commands-5m.png`

## Forecast Lock Event Totals

forecast cache stampede protection에서 발생한 lock 이벤트 누적 수를 보여준다.

각 항목의 의미는 다음과 같다.

- `lock_acquired`: Redis lock 획득에 성공한 요청 수
- `lock_wait`: 다른 요청이 이미 lock을 잡고 있어 캐시가 채워지기를 기다린 횟수
- `lock_release`: lock owner가 응답을 생성하고 Redis write 후 lock을 정상 해제한 횟수
- `lock_fallback`: 기다렸지만 캐시가 채워지지 않아 직접 계산 fallback으로 내려간 횟수
- `lock_release_error`: lock 해제 중 오류가 발생한 횟수

현재 캡처에서는 `lock_acquired=1`, `lock_release=1`, `lock_wait=18`, `lock_fallback=0` 흐름이 확인된다. cold-cache 상태에서 동시 요청을 보냈을 때 하나의 요청만 lock winner가 되어 forecast 응답을 생성했고, 나머지 요청들은 잠깐 기다린 뒤 Redis에 채워진 값을 읽었다는 뜻이다.

특히 `lock_fallback=0`이라는 점이 중요하다. 대기 요청들이 제한된 retry 안에 캐시 값을 읽는 데 성공했으므로, 중복 DB 조회와 중복 응답 생성이 발생하지 않았다는 근거로 사용할 수 있다.

Image: `build/reports/redis-cache-grafana/forecast-lock-event-totals.png`

## Forecast Lock Events 5m

최근 5분 동안 발생한 forecast lock 이벤트를 시간 흐름으로 보여준다.

이 패널은 stampede protection이 실제 요청 구간에서 어떤 순서로 동작했는지 확인하는 데 유용하다. 정상적인 흐름은 다음과 같다.

1. cold-cache 동시 요청이 들어온다.
2. 한 요청만 `lock_acquired`를 기록한다.
3. 나머지 요청은 `lock_wait`를 기록하며 짧게 대기한다.
4. lock owner가 forecast 응답을 생성하고 Redis에 저장한다.
5. lock owner가 `lock_release`를 기록한다.
6. 대기 요청은 Redis 값을 읽고 응답한다.

현재 캡처에서는 `lock_wait`가 workload 시점에 집중적으로 증가하고, `lock_acquired`와 `lock_release`가 각각 1회만 발생한다. 이는 Redis lock이 동시 miss 상황에서 중복 재계산을 억제했다는 시각적 근거다.

Image: `build/reports/redis-cache-grafana/forecast-lock-events-5m.png`

## AI Packing Request Total

`/api/card/course/{courseId}/packing-recommendation` 엔드포인트에 들어온 누적 요청 수를 보여준다.

이 패널은 AI packing recommendation workload가 실제 API까지 도달했는지 확인하는 기준점이다. AI 캐시 효과를 보려면 먼저 이 요청 수가 증가해야 한다. 이후 `AI Packing Events 5m` 패널에서 같은 시간대에 cache miss, AI generation, fallback, cache hit가 어떻게 발생했는지 함께 보면 된다.

forecast cache 실험의 `Forecast Request Total`과 같은 역할을 한다. 즉, 캐시 이벤트만 보는 것이 아니라 실제 API 요청량과 캐시 이벤트가 같은 구간에서 증가했는지 확인하기 위한 기준 패널이다.

Image: `build/reports/redis-cache-grafana/ai-packing-request-total.png`

## AI Packing Cache Hit Ratio

AI packing recommendation Redis 캐시의 hit ratio를 보여준다.

계산식은 `cache_hit / (cache_hit + cache_miss)`다. AI 추천 결과가 Redis에 저장된 상태에서 동일한 courseId, date, timeBucket, altitudeCorrection 조합으로 반복 요청하면 hit ratio가 올라가야 한다.

현재 캡처에서는 hit ratio가 약 90.9%로 나타난다. 첫 요청에서 cache miss가 발생하고, AI provider 호출이 성공한 뒤 Redis write가 1회 발생했으며, 이후 동일 key 반복 요청이 cache hit로 처리됐다는 의미다.

이 수치는 AI 호출 최적화에서 중요하다. 일반적인 DB 캐시는 DB 조회를 줄이는 것이 핵심이지만, AI recommendation 캐시는 외부 AI API 호출 자체를 줄이는 것이 핵심이다. hit ratio가 높다는 것은 반복 요청 대부분이 외부 AI provider까지 가지 않고 Redis에 저장된 추천 결과를 재사용했다는 뜻이다.

참고로 AI API key가 없거나 AI 호출이 실패하는 환경에서는 이 값이 0%로 나올 수 있다. 이 서비스는 fallback/static 응답을 AI 결과처럼 캐시하지 않도록 설계되어 있으므로, AI provider 호출이 성공하지 않으면 cache write가 발생하지 않는다.

Image: `build/reports/redis-cache-grafana/ai-packing-cache-hit-ratio.png`

## AI Packing Events 5m

최근 5분 동안 발생한 AI packing recommendation 관련 이벤트를 보여준다.

주요 이벤트의 의미는 다음과 같다.

- `cache_miss`: Redis에 AI recommendation 값이 없었던 요청
- `cache_hit`: Redis에 저장된 AI recommendation을 사용한 요청
- `cache_write`: 성공한 AI recommendation을 Redis에 저장한 횟수
- `ai_generate_attempt`: AI recommendation 생성을 시도한 횟수
- `ai_generate_success`: AI provider 응답을 성공적으로 파싱해 AI recommendation을 만든 횟수
- `fallback`: AI key 없음, AI 응답 없음, AI 실패 등으로 fallback recommendation을 반환한 횟수
- `ai_generate_error`: AI 호출 또는 파싱 중 예외가 발생한 횟수
- `cache_read_error`, `cache_write_error`: Redis read/write 또는 JSON 처리 오류

현재 캡처에서는 AI cache-aside의 정상 흐름이 보인다.

1. 첫 요청에서 `cache_miss` 발생
2. `ai_generate_attempt` 증가
3. AI 응답 성공 시 `ai_generate_success` 증가
4. 성공한 AI 응답을 Redis에 저장하면서 `cache_write` 증가
5. 반복 요청에서 `cache_hit` 증가
6. 이후 `ai_generate_attempt` 증가가 둔화되거나 멈춤

현재 실험에서는 `ai_generate_attempt=1`, `ai_generate_success=1`, `cache_write=1`, `cache_hit=10`, `fallback=0` 흐름이 확인됐다. 즉, 동일한 AI recommendation 요청을 여러 번 보냈지만 외부 AI 호출은 최초 1회만 수행되고, 이후 요청은 Redis cache hit로 처리됐다.

AI API key가 없거나 AI 호출이 실패하는 환경에서는 `fallback`이 증가하고 `cache_write`와 `cache_hit`가 증가하지 않을 수 있다. 이 또한 의도된 정책이다. fallback 응답을 Redis에 저장하지 않기 때문에, 임시 대체 응답이 장시간 캐시에 남아 실제 AI 추천처럼 재사용되는 문제를 피한다.

Image: `build/reports/redis-cache-grafana/ai-packing-events-5m.png`

## AI Packing API Latency

AI packing recommendation API의 평균 응답 시간과 p95 응답 시간을 보여준다.

AI API key가 있는 환경에서는 첫 요청이 외부 AI provider 호출을 포함하기 때문에 상대적으로 느릴 수 있다. Redis cache warm-up 이후 동일 key 반복 요청이 cache hit로 처리되면 외부 AI 호출을 건너뛰므로 latency가 낮아져야 한다.

현재 캡처는 AI API key가 설정된 상태에서 warm-up 이후 Redis cache hit가 발생한 구간의 latency를 보여준다. 첫 요청은 외부 AI provider 호출을 포함하므로 느릴 수 있지만, 이후 동일 key 요청은 Redis에서 바로 추천 결과를 읽기 때문에 latency가 낮아지는 구조다.

AI cache 최적화 효과를 더 명확히 보여주려면 baseline과 cache-enabled를 나눠 비교하는 것이 좋다. baseline은 Redis cache를 비우거나 비활성화하고 반복 요청마다 AI provider 호출이 발생하는 상태이고, cache-enabled는 첫 요청 이후 Redis hit로 반복 요청이 처리되는 상태다.

Image: `build/reports/redis-cache-grafana/ai-packing-api-latency.png`

## Recommended Presentation Flow

발표나 결과 정리에서는 아래 순서로 이미지를 배치하면 흐름이 자연스럽다.

1. `forecast-request-total.png`: 실험 요청이 실제로 들어갔음을 먼저 보여준다.
2. `cache-event-totals.png`: miss, write, hit의 전체 구조를 설명한다.
3. `cache-hit-ratio-total.png`: 반복 조회 대부분이 Redis hit로 처리됐음을 숫자로 요약한다.
4. `cache-events-5m.png`: 시간 흐름상 miss 이후 write, 그리고 hit 증가가 이어졌음을 보여준다.
5. `forecast-db-repository-calls-5m.png`: cache hit가 DB repository 호출을 줄이는 근거를 제시한다.
6. `forecast-api-latency.png` 또는 `forecast-avg-latency-5m.png`: 응답 시간 관점의 효과를 설명한다.
7. `mysql-commands-5m.png`: MySQL 레벨의 보조 지표로 마무리한다.
8. `forecast-lock-event-totals.png`: 동시 miss 상황에서 lock winner가 1회만 발생했음을 보여준다.
9. `forecast-lock-events-5m.png`: lock wait 후 cache hit로 이어지는 stampede protection 흐름을 설명한다.
10. `ai-packing-request-total.png`: AI packing recommendation 요청이 들어왔음을 보여준다.
11. `ai-packing-events-5m.png`: AI 호출 1회, cache write 1회, 이후 cache hit 증가 흐름을 설명한다.
12. `ai-packing-cache-hit-ratio.png`: 반복 AI recommendation 요청 대부분이 Redis hit로 처리됐음을 숫자로 요약한다.
13. `ai-packing-api-latency.png`: AI provider 호출을 Redis hit로 우회할 때 latency 절감 효과를 비교할 패널로 소개한다.

## Current Experiment Caveats

현재 캡처는 Redis cache-aside가 정상 동작하는지 확인하는 1차 실험 자료다. 더 강한 성능 비교 자료로 쓰려면 baseline과 cache-enabled를 같은 조건에서 각각 캡처해야 한다.

비교 실험을 할 때는 다음 조건을 맞춰야 한다.

- 같은 course id 사용
- 같은 startDateTime 사용
- 같은 요청 수와 동시성 사용
- baseline 실행 전 Redis cache disabled
- cache-enabled 실행 전 Redis FLUSHDB
- Prometheus scrape interval을 고려해 workload 후 15~30초 대기

이 조건을 맞추면 latency, DB repository calls, MySQL commands 패널을 더 설득력 있게 비교할 수 있다.
