# 오르는오늘

오르는오늘은 산행 전 산과 코스를 선택하면 출발 시각 기준의 산행 예보, 정상/하산 시점의 날씨 변화, 안전 특보, AI 준비물 추천을 한 화면에서 확인할 수 있는 등산 날씨 서비스입니다.

## 화면

### 메인

![메인 화면](docs/images/main-page.png)

### 일기 예보

![일기 예보 화면](docs/images/forecast-page.png)

## 주요 기능

- 산 목록과 코스 목록 조회
- 산별 카드 UI와 산 아래/정상 날씨 요약
- 출발일과 출발 시간 기반 코스 예보 조회
- 시작, 정상, 하산 예상 시점별 기온, 강수, 바람, 습도 제공
- Redis Stream 기반 AI 준비물 추천 비동기 처리
- 기상청 특보를 5분마다 수집해 코스가 지나는 특보구역과 산행 시간에 맞춰 표시
- 함께 가기: 날짜와 코스 후보를 링크로 보내면 친구들이 로그인 없이 갈 수 있는 날을 고르고, 만든 사람이 하나로 확정
- Swagger UI, Prometheus, Grafana 기반 API 문서와 모니터링

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| Frontend | Vue 3, TypeScript, Vite, Vue Router, TanStack Vue Query, Emotion CSS |
| Backend API | Java 21, Spring Boot 4, Spring Web MVC, Spring Security, Spring Data JPA, Spring Data Redis |
| Worker | Spring Batch, Scheduler, KMA API 연동, Redis Stream Consumer, Claude API 연동 |
| Database/Cache | MySQL 8.4, Redis 7.4 |
| Infra/Monitoring | Docker Compose, Nginx, Prometheus, Grafana, cAdvisor, MySQL Exporter |

## 아키텍처

> 프로젝트 구조 이미지는 여기에 삽입해 주세요.

```md
![프로젝트 구조](docs/images/project-structure.png)
```

## 성능 개선 과정

### 1. 재사용성 높은 데이터 캐시

같은 코스 예보를 101번 요청했을 때 DB 조회 횟수입니다. 위가 Redis 캐시를 껐을 때(101번), 아래가 켰을 때(1번)입니다.

![Redis 캐시를 껐을 때 DB 조회 횟수, 101번](docs/images/performance-redis-cache-before.png)
![Redis 캐시를 켰을 때 DB 조회 횟수, 1번](docs/images/performance-redis-cache-after.png)

네 가지 조회의 횟수가 같아 선이 하나로 겹쳐 보입니다. 조회별 횟수는 그래프 아래 표에 있습니다.

코스 예보 조회는 같은 `courseId`, `startDateTime` 조합으로 반복 요청될 가능성이 높습니다. 매 요청마다 코스, 산, 격자, 예보, 하루 최저·최고기온 데이터를 DB에서 다시 조합하면 동일한 응답을 만들기 위해 불필요한 DB 조회와 응답 생성 비용이 반복됩니다.

이를 줄이기 위해 Redis cache-aside 전략을 적용했습니다.

```text
course-forecast:{courseId}:{startDateTime}
```

처리 흐름은 다음과 같습니다.

1. API 요청이 들어오면 Redis에서 코스 예보 응답을 먼저 조회합니다.
2. 캐시 hit이면 DB 조합 없이 바로 응답합니다.
3. 캐시 miss이면 기존 로직으로 예보 응답을 생성합니다.
4. 생성된 응답을 TTL(기본 300초)과 함께 Redis에 저장한 뒤 반환합니다.

2026-12-21에 같은 코스, 같은 출발 시각의 예보를 101번(첫 요청 1번, 하나씩 20번, 20명이 동시에 80번) 요청해 비교했습니다.

| | 캐시 끔 | 캐시 켬 |
| --- | --- | --- |
| 예보용 DB 조회 (네 가지 각각) | 101번 | 1번 |
| MySQL `SELECT` 합계 | 717번 | 14번 |
| 캐시 hit / miss | - | 100번 / 1번 (hit 99%) |
| 실패한 요청 | 0번 | 0번 |

캐시를 켜면 첫 요청만 DB를 읽고 나머지 100번은 Redis에 저장한 응답을 돌려줍니다. 응답 시간의 중앙값은 57ms에서 25ms로 줄었지만, 요청이 적고 서버를 새로 띄운 직후라 참고용입니다.

이 결과는 모두가 같은 코스와 출발 시각을 볼 때의 값입니다. 서로 다른 코스를 보면 코스와 출발 시각마다 첫 요청은 DB를 읽습니다. 캐시와 아래의 스탬피드 잠금은 기본으로 켜져 있습니다([결정 기록 0019](docs/adr/0019-forecast-cache-on-by-default.md)). 다시 측정하는 방법은 [모니터링 문서](today-up-be/MONITORING.md#redis-cache-experiment)에 있습니다.

### 2. 캐시 스탬피드 방지

![캐시 스탬피드 방지](docs/images/performance-cache-stampede.png)


캐시 스탬피드는 특정 key가 만료되는 순간 같은 데이터를 요청하는 다수의 요청이 동시에 cache miss를 만나고, 모든 요청이 DB 조회와 응답 재계산을 수행하는 문제입니다. 캐시를 도입했더라도 만료 시점에 부하가 한꺼번에 몰리면 DB와 API 서버에 순간적인 스파이크가 발생할 수 있습니다.

오늘 오름은 Redis lock을 이용해 같은 cache key에 대한 동시 재계산을 제한했습니다.

```text
lock:course-forecast:{courseId}:{startDateTime}
```

동작 방식은 다음과 같습니다.

1. cache miss가 발생하면 먼저 Redis lock 획득을 시도합니다.
2. lock을 획득한 1개 요청만 DB 조회와 응답 생성을 수행합니다.
3. 나머지 요청은 짧게 대기한 뒤 Redis cache를 다시 조회합니다.
4. lock 획득 요청이 캐시를 채우면 대기 요청은 직접 계산하지 않고 캐시 값을 반환합니다.
5. 제한된 재시도 안에 캐시가 채워지지 않으면 fallback 경로로 직접 계산합니다.

발표 자료의 cold-cache 동시 요청 실험에서는 총 80개 요청 중 19개 요청이 같은 cache key에 대해 lock 경합을 했고, 1개 요청만 lock을 획득해 cache를 생성했습니다. 나머지 18개 요청은 직접 계산하지 않고 대기 후 캐시를 재사용했습니다.

### 3. AI 준비물 추천 캐시


![AI 준비물 추천 캐시](docs/images/performance-ai-cache.png)


AI 준비물 추천은 외부 AI API 호출이 포함되어 일반 DB 조회보다 응답 시간이 길고 호출 비용이 발생합니다. 같은 산, 같은 코스, 같은 출발 시간대라면 사용자에게 필요한 준비물 추천은 동일한 예보 컨텍스트를 기반으로 생성되므로 매번 새 AI 응답을 생성할 필요가 없습니다.

이를 위해 AI 추천 결과도 Redis에 저장합니다.

```text
ai-packing:{courseId}:{yyyyMMdd}:{timeBucket}
```

`timeBucket`은 `night`, `morning`, `afternoon`, `evening`으로 나누어 분 단위 요청 차이를 하나의 시간대로 묶습니다. 준비물 추천은 분 단위로 달라질 가능성이 낮기 때문에, 날짜와 넓은 시간대를 기준으로 캐시 key를 설계해 재사용률을 높였습니다.

적용 정책은 다음과 같습니다.

- 성공한 AI 응답은 4시간, 실패한 결과는 1분만 저장합니다. 실패하면 곧 다시 시도할 수 있습니다.
- fallback/static 응답은 AI 결과처럼 캐시하지 않습니다.
- 기본 TTL은 `AI_PACKING_CACHE_TTL=PT4H`입니다.
- 동일한 코스, 날짜, 시간대 조건의 반복 요청은 외부 AI 호출 없이 캐시된 추천을 반환합니다.

이 방식으로 반복 요청에서 AI API 호출 수, 토큰 비용, tail latency를 줄이고, 외부 AI provider가 느리거나 불안정한 상황에서도 이미 생성된 추천을 안정적으로 재사용할 수 있습니다.

### 4. 산 목록의 N+1 제거와 예보 인덱스

산 목록(`GET /api/card/mountain`)을 1번 요청했을 때 DB 조회 횟수입니다. 위가 수정 전(52번), 아래가 수정 후(2번)입니다.

![수정 전 산 목록 요청 1번의 DB 조회 횟수, 52번](docs/images/performance-n-plus-one-before.png)
![수정 후 산 목록 요청 1번의 DB 조회 횟수, 2번](docs/images/performance-n-plus-one-after.png)

산 목록을 조회한 뒤 산 17개마다 코스 확인, 현재 예보, 사진을 따로 조회해 1 + 17 × 3 = 52번이 나갔습니다. 다음과 같이 2번으로 묶었습니다.

1. 산과 사진을 `join fetch`로 함께 가져오고, 사진이 있는 코스가 있는지는 같은 쿼리의 `where exists`로 확인합니다.
2. 현재 예보는 모든 구역을 `in`으로 묶어 한 번에 가져옵니다.

조회 횟수만 줄이니 응답은 오히려 느려졌습니다. 실행 계획을 보니 예보를 시각으로 찾는 인덱스가 없어 같은 예보 약 1만 줄을 두 번 읽고 있었습니다. 예보 테이블에 유니크 제약 `(grid_id, type, date_time)`을 넣어 해결했습니다. 이 제약은 예보를 찾는 복합 인덱스로 쓰이고, 같은 예보가 두 번 저장되는 것도 막습니다.

| 응답 시간 중앙값 | 인덱스 없음 | 인덱스 있음 |
| --- | --- | --- |
| 수정 전 (52번 조회) | 23.1ms | 15.5ms |
| 수정 후 (2번 조회) | 27.0ms | **8.3ms** |

위 표는 쿼리와 인덱스를 하나씩 바꿔 가며 잰 값입니다. 아래는 모두 적용하기 전과 후의 서버를 동시에 띄우고 같은 요청을 번갈아 보내며 잰 평균 응답 시간입니다. 35.4ms에서 5.9ms로 줄었습니다.

![산 목록의 평균 응답 시간, 수정 전 35.4ms, 수정 후 5.9ms](docs/images/performance-mountain-list-response-time.png)

산이 1개든 10개든 조회가 2번인지 테스트로 확인합니다. 열 순서를 정한 이유, 저장 속도에 주는 영향, 검토한 다른 방법은 [결정 기록 0012](docs/adr/0012-mountain-list-queries-and-forecast-index.md)에 있습니다.

### 5. 코스 상세의 N+1 제거

코스 상세(`GET /api/courses/{courseId}`)는 코스가 지나는 예보 구역마다 DB를 한 번씩 더 조회했습니다. 원인은 응답에 넣던 코스 지점 목록(`points`)이었는데, 화면이 쓰지 않는 값이라 빠르게 가져오는 대신 응답에서 뺐습니다.

구역을 가장 많이 지나는 코스에서 DB 조회는 11번에서 4번으로, 응답 크기는 약 71KB에서 275바이트로, 평균 응답 시간은 8.2ms에서 3.9ms로 줄었습니다.

![코스 상세의 평균 응답 시간, 수정 전 8.2ms, 수정 후 3.9ms](docs/images/performance-course-detail-response-time.png)

뺀 이유와 검토한 다른 방법은 [결정 기록 0013](docs/adr/0013-course-detail-without-points.md)에 있습니다.

### 6. AI를 기다리는 동안 DB 연결과 스레드 돌려주기

예보 화면은 AI 추천이 올 때까지 최대 약 60초 동안 서버와 연결을 유지합니다. 그동안 DB를 쓰지 않는데도 DB 연결을 하나씩 잡고 있어, 10명이 기다리면 연결 10개가 모두 묶이고 산 목록까지 응답하지 못했습니다. 기다리는 일을 맡은 스레드도 11개뿐이라 12번째 사람부터는 앞사람이 끝나야 AI 요청이 접수됐습니다.

1. `open-in-view`를 꺼서, 응답이 끝날 때가 아니라 DB 조회가 끝날 때 연결을 돌려줍니다.
2. 기다리는 일을 가상 스레드(Java 21)로 옮겨, 쉬는 동안 실제 스레드를 차지하지 않게 합니다.

AI가 답하지 않는 상황에서 기다리는 사람을 50명까지 늘리며 수정 전후 서버를 동시에 쟀습니다.

![AI를 기다리는 사람이 늘어날 때 수정 전후의 DB 연결, 접수된 사람, 산 목록 응답 횟수](docs/images/performance-ai-wait-db-connection.png)

| | 수정 전 | 수정 후 |
| --- | --- | --- |
| 사용 중인 DB 연결 (최대) | 10개 (전부) | **0개** |
| AI 요청이 접수된 사람 | 50명 중 10명 | **50명 중 50명** |
| 정상으로 응답한 산 목록 | 120번 중 20번 | **120번 중 120번** |

측정 방법과 검토한 다른 방법은 [결정 기록 0014](docs/adr/0014-release-resources-while-waiting-for-ai.md)에 있습니다.

### 7. AI 병렬 호출과 동시 호출 수 제한

수집 서버는 Redis Stream에서 요청을 꺼내 AI를 한 건씩 불렀습니다. 화면은 약 60초만 기다리므로, 서로 다른 코스의 요청이 몰리면 뒤쪽 사람은 추천을 받지 못했습니다.

1. 요청마다 가상 스레드를 하나씩 쓰고, 동시에 부르는 수는 `Semaphore`로 5건까지 제한합니다.
2. 빈자리가 난 만큼만 Stream에서 꺼냅니다.
3. 처리하던 중 서버가 꺼져 끝나지 않은 요청은 2분 뒤 다시 처리하고, 끝난 요청은 Stream에서 지웁니다.

5초 뒤에 답하는 가짜 AI 서버를 두고 서로 다른 코스 20건을 한꺼번에 요청했습니다.

![AI 요청 20건을 한꺼번에 보냈을 때 수정 전후의 완성된 추천 수와 동시에 부른 수](docs/images/performance-ai-parallel-calls.png)

| | 수정 전 | 수정 후 |
| --- | --- | --- |
| AI 추천을 받은 화면 | 20개 중 11개 | **20개 중 20개** |
| 마지막으로 추천을 받은 시간 | 58.7초 (나머지는 시간 초과) | **22.5초** |

측정 방법과 검토한 다른 방법은 [결정 기록 0015](docs/adr/0015-parallel-ai-calls-with-limit.md)에 있습니다.

### 8. AI 중복 호출 막기 (캐시 스탬피드)

저장된 추천이 없는 순간에 같은 코스를 여러 명이 동시에 보면, 모두 "없음"을 확인하고 각자 AI 요청을 등록했습니다.

1. "만드는 중" 표시를 `SET NX`로 남기고, 성공한 한 명만 AI 요청을 등록합니다. 표시와 등록은 Lua 스크립트로 한 번에 실행합니다.
2. 수집 서버는 AI를 부르기 직전에 완성된 추천이 있는지 다시 확인합니다.

가짜 AI 서버를 두고 코스 20개에 차례로 50명씩 동시에 요청했습니다.

![코스 20개에 50명씩 동시에 요청했을 때 수정 전후의 AI 호출 횟수](docs/images/performance-ai-duplicate-calls.png)

| | 수정 전 | 수정 후 |
| --- | --- | --- |
| AI를 부른 횟수 (20번이면 중복 없음) | 69번 | **20번** |

측정 방법과 검토한 다른 방법은 [결정 기록 0017](docs/adr/0017-request-ai-once.md)에 있습니다.

## 프로젝트 구조

```text
.
├── docker-compose.yml
├── today-up-fe
│   ├── src
│   │   ├── components
│   │   ├── composables
│   │   ├── pages
│   │   ├── router
│   │   ├── styles
│   │   └── types
│   ├── Dockerfile
│   ├── nginx.conf
│   └── package.json
└── today-up-be
    ├── app-api
    ├── app-common
    ├── app-domain
    ├── app-worker
    ├── initdb
    ├── monitoring
    └── storage
```

### Backend Modules

| 모듈 | 역할 |
| --- | --- |
| `app-api` | 클라이언트 API, 인증, Swagger, 정적 스토리지 서빙, 개발용 seed API |
| `app-domain` | JPA Entity, Repository, 도메인 enum/model |
| `app-common` | 공통 예외와 공통 웹 의존성 |
| `app-worker` | 기상청 API 수집, 예보 배치 처리, AI 준비물 추천 비동기 처리 |

## 실행 방법

### 사전 준비

- Docker Desktop
- Java 21
- Node.js 22 이상
- pnpm

Docker Compose 실행만 할 경우 Java, Node.js, pnpm은 로컬에 직접 설치하지 않아도 됩니다.

### Docker Compose 실행

루트 디렉터리에서 전체 스택을 실행합니다.

```bash
docker compose up --build --watch
```

실행해 둔 채로 코드를 저장하면 바뀐 부분의 이미지만 다시 빌드되고 컨테이너가 교체됩니다. 화면은 약 10초, 서버는 약 20~30초 걸리고, 화면은 브라우저를 새로고침해야 보입니다. 로그에 `Watch enabled`가 나온 뒤부터 감시합니다. `Ctrl+C`를 누르면 컨테이너도 함께 멈춥니다.

이미 뒤에서 실행 중인 컨테이너에는 `docker compose watch`로 감시만 붙일 수 있습니다. 코드를 고치지 않고 띄워만 둘 때는 `docker compose up -d --build`를 씁니다.

초기 데이터 SQL, `.env`, `docker-compose.yml`을 바꿨을 때는 명령을 다시 실행해야 합니다.

처음 실행하면 다음 순서로 초기화됩니다.

1. MySQL, Redis 실행
2. API 서버 실행 및 JPA 스키마 생성
3. `today-up-be/initdb/99_all.sql` 초기 데이터 적재
4. Worker, Frontend, Prometheus, Grafana 실행
5. Worker가 기상청 예보를 받아 저장 (약 2~3분)

처음 띄우기 전에 `.env.example`을 `.env`로 복사하고 `JWT_SECRET_KEY`를 채웁니다. 비어 있으면 실행되지 않습니다. 만드는 방법은 파일 안에 있습니다.

예보는 모두 기상청에서 받습니다. 루트 `.env`에 `KMA_API_KEY`가 없으면 예보가 "정보 없음"으로 나옵니다.

예전 버전을 띄운 적이 있다면 데이터베이스에 개발용 가짜 예보가 남아 있습니다. [문제 해결 기록 10번](docs/troubleshooting.md#10-메인-화면과-예보-화면의-기온이-크게-다르다)의 순서로 한 번 정리합니다.

서비스 접속 정보는 다음과 같습니다.

| 서비스 | URL |
| --- | --- |
| Frontend | http://localhost:5173 |
| Backend API | http://localhost:18081 |
| Swagger UI | http://localhost:18081/swagger-ui |
| Redis | localhost:16379 |
| MySQL | localhost:13306 |
| Grafana | http://localhost:13000 |
| Prometheus | http://localhost:19090 |
| cAdvisor | http://localhost:18080 |

컨테이너 상태 확인:

```bash
docker compose ps
```

로그 확인:

```bash
docker compose logs -f api
docker compose logs -f worker
```

종료:

```bash
docker compose down
```

볼륨까지 삭제:

```bash
docker compose down -v
```

## 환경 변수

루트의 `.env.example`을 `.env`로 복사한 뒤 값을 채우거나, 실행 환경에 값을 설정합니다. `.env`는 저장소에 올리지 않습니다. 개발용 기본값이 있는 항목은 비워도 애플리케이션이 실행될 수 있지만, 외부 API 연동 품질은 키 설정 여부에 따라 달라집니다.

| 변수 | 설명 |
| --- | --- |
| `KMA_API_KEY` | 기상청 API 기본 키 |
| `KMA_API_KEY_MOUNTAIN` | 산악 기상 API 키 |
| `KMA_API_KEY_SHORT` | 단기 예보 API 키 |
| `KMA_API_KEY_ULTRA` | 초단기 예보 API 키 |
| `KMA_API_KEY_MIDTERM` | 중기 예보 API 키 |
| `ANTHROPIC_API_KEY` | Claude API 키. 비워 두면 AI 준비물 추천을 만들지 않음 |
| `AI_PACKING_MODEL` | AI 준비물 추천 모델. 기본값 `claude-opus-5-6` |
| `AI_PACKING_EFFORT` | 모델이 생각하는 정도(`low`~`max`). 기본값 `low` |
| `AI_PACKING_TIMEOUT` | Claude의 답을 기다리는 최대 시간. 기본값 `PT50S` |
| `REDIS_CACHE_ENABLED` | 코스 예보 Redis 캐시 사용 여부. 기본값 `true` |
| `REDIS_STAMPEDE_LOCK_ENABLED` | 캐시가 빈 순간에 한 요청만 DB를 읽게 하는 잠금. 기본값 `true` |
| `AI_PACKING_CACHE_TTL` | AI 준비물 추천 Redis 캐시 TTL. 기본값 `PT4H` |
| `AI_PACKING_CACHE_ERROR_TTL` | 실패한 AI 추천 결과를 저장하는 시간. 기본값 `PT1M` |
| `AI_PACKING_STREAM_CONCURRENCY` | 수집 서버가 AI를 동시에 부르는 최대 수. 기본값 `5` |
| `JWT_SECRET_KEY` | **필수.** 로그인 토큰을 서명하는 비밀 키. 32자 이상의 임의 값을 각자 만들어 넣음. 비어 있으면 서버가 켜지지 않음 |
| `GRAFANA_ADMIN_USER` | Grafana 관리자 계정 |
| `GRAFANA_ADMIN_PASSWORD` | Grafana 관리자 비밀번호 |

## 로컬 개발

### Backend

```bash
cd today-up-be
./gradlew :api:bootRun
```

API 서버를 이렇게 직접 켤 때는 환경 변수 `JWT_SECRET_KEY`를 먼저 설정합니다.

Worker 실행:

```bash
cd today-up-be
./gradlew :worker:bootRun
```

테스트:

```bash
cd today-up-be
./gradlew test
```

### Frontend

```bash
cd today-up-fe
pnpm install
pnpm dev
```

프론트 개발 서버는 `vite.config.ts`의 proxy 설정을 통해 API 서버로 요청을 전달합니다.

## 주요 API

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/auth/sign-up` | 회원가입 |
| `POST` | `/api/auth/sign-in` | 로그인 |
| `GET` | `/api/users/me` | 내 프로필 조회 |
| `GET` | `/api/mountains` | 산 목록 조회 |
| `GET` | `/api/mountains/{mountainId}` | 산 상세 조회 |
| `GET` | `/api/courses/{courseId}` | 코스 상세 조회 |
| `GET` | `/api/forecasts` | 예보 조회 |
| `GET` | `/api/card/mountain` | 산 카드 목록 조회 |
| `GET` | `/api/card/mountain/{mountainId}/course` | 산별 코스 목록 조회 |
| `GET` | `/api/card/course/{courseId}/forecast` | 코스별 산행 예보 조회 |
| `GET` | `/api/card/course/{courseId}/packing-recommendation` | AI 준비물 추천 조회 |
| `GET` | `/api/card/course/{courseId}/packing-recommendation/stream` | AI 준비물 추천 SSE 스트림 |
| `GET` | `/api/courses/{courseId}/warnings` | 산행 시간과 겹치는 기상 특보 |
| `GET` | `/api/warnings` | 산별·지역별 현재 기상 특보 |
| `POST` | `/api/hiking-plans` | 함께 가기: 산행 만들기 (로그인) |
| `GET` | `/api/users/me/hiking-plans` | 함께 가기: 내가 만든 산행 (로그인) |
| `GET` | `/api/hiking-plans/{linkToken}` | 함께 가기: 링크로 산행 보기 |
| `POST` | `/api/hiking-plans/{linkToken}/participants` | 함께 가기: 이름 적고 참여 |
| `PUT`, `DELETE` | `/api/hiking-plans/{linkToken}/candidates/{candidateId}/vote` | 함께 가기: 갈 수 있는 후보 고르기, 취소 |
| `POST` | `/api/hiking-plans/{linkToken}/candidates` | 함께 가기: 후보 추가 (만든 사람) |
| `PUT`, `DELETE` | `/api/hiking-plans/{linkToken}/confirmation` | 함께 가기: 확정, 확정 취소 (만든 사람) |

상세 스펙은 실행 후 Swagger UI에서 확인할 수 있습니다.

```text
http://localhost:18081/swagger-ui
```

## 데이터

- `today-up-be/initdb`에는 산, 코스, 이미지, 격자 좌표, 코스별 특보구역과 중기예보 지역 초기 적재 SQL이 있습니다.
- `today-up-be/storage/mountain`에는 산 이미지가 있습니다.
- `today-up-be/storage/course`에는 코스 SVG 이미지가 있습니다.
- Docker Compose 실행 시 `today-up-be/storage`가 API 컨테이너의 `/app/storage`로 마운트됩니다.

## 모니터링

Prometheus와 Grafana가 함께 실행됩니다.

- Prometheus: http://localhost:19090
- Grafana: http://localhost:13000
- 기본 Grafana 계정은 별도 설정이 없으면 `admin` / `admin`입니다.

Spring Actuator는 API와 Worker에서 `health`, `info`, `prometheus`, `metrics` 엔드포인트를 노출합니다.

## 개발 일지

- [1주차 - 2026.05.15](https://far-jasmine-972.notion.site/DAY1_0515-361b7a564739808e9d22f9c7cfead6bf?source=copy_link)
- [2주차 - 2026.05.22](https://www.notion.so/DAY2_0522-368b7a5647398056a04eefdf9104b378?source=copy_link)
- [3주차 - 2026.05.29](https://far-jasmine-972.notion.site/DAY3_0529-36fb7a564739804d8bfddcad8dae96b1?source=copy_link)
- [5주차 - 2026.06.12](https://far-jasmine-972.notion.site/DAY4_0612-37db7a56473980de920ee08b9c889c47?source=copy_link)

## 결정 기록과 문제 해결 기록

- [결정 기록](docs/adr/README.md): 왜 이렇게 만들었는지, 앞으로 무엇을 바꾸려 하는지
- [문제 해결 기록](docs/troubleshooting.md): 겪은 문제의 증상, 원인, 해결 방법
