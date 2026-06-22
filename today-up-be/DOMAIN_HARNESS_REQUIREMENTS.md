# Domain Harness Requirements

목적: `Team6-6CanDoIt/backend`와 `/Users/genius00hwan/Downloads/today-up-features`를 기준으로, 실제 하네스 작성 전에 기능별 요구사항과 도메인 경계를 4개 모듈 구조에 맞춰 정리한다.

## Source

- 기능 요구사항: `/Users/genius00hwan/Downloads/today-up-features/기능 ... .md`
- 구현 참조: `../../Team6-6CanDoIt/backend`
- 마이그레이션 기준: `BE_MIGRATION_TODO.md`
- 대상 구조: `app-common`, `app-domain`, `app-api`, `app-worker`

## Overall Architecture

```text
FE(Vue)
  -> app-api: HTTP API, auth, Swagger, API DTO, S3 upload entry
  -> app-domain: entity/domain/use case/repository/querydsl
  -> app-common: exceptions, shared weather/activity/time utilities
  -> app-worker: KMA API ingestion, Spring Batch, JDBC writes, Redis cache writes

KMA -> app-worker -> MySQL/Redis -> app-api -> FE
S3 <- app-api(report/profile image upload)
```

## Module Rules

- `app-common`: 예외, 고도/체감온도/활동지수/추천 코멘트/시간 유틸.
- `app-domain`: User, Mountain, Course, Forecast, Grid, Image, Report, Like, CardHistory 엔티티와 유스케이스.
- `app-api`: `/user`, `/card`, `/card/interaction` 컨트롤러와 API 서비스, JWT, 이미지 업로드.
- `app-worker`: KMA 호출, 단기/초단기/산악 예보 배치, Redis TTL 캐시, JDBC writer.
- 소스의 15개 모듈은 재생성하지 않고 위 4개 모듈로 접는다.

## Domain Requirements

### 1. User/Auth

- 회원가입: loginId, password, nickname 저장. loginId/nickname 중복과 형식 검증을 분리 API로 제공한다.
- 로그인: loginId/password 검증 후 JWT access token 반환.
- 마이페이지: 프로필, 최근 본 카드 이력, 내가 쓴 제보, 좋아요 제보를 조회한다.
- 프로필 수정: 닉네임 변경, 프로필 이미지 변경. 이메일/아이디는 변경하지 않는다.
- Harness 대상: 중복/형식 검증, 로그인 실패, JWT 필요 API, 프로필 조회/수정.

### 2. Mountain/Course/Search

- 산 목록: 산악형 국립공원/대상 산 카드 목록과 대표 날씨 요약을 제공한다.
- 코스 목록: 선택한 산의 코스 목록을 제공한다.
- 코스 상세: 거리, 소요시간, 고도, 일출/일몰, 코스 포인트를 제공한다.
- 선택 유지: FE는 산/코스/날짜 선택값을 1시간 유지하며 API는 선택값 기반 조회를 안정적으로 처리한다.
- Harness 대상: 산 목록, 산별 코스, 없는 산/코스, 코스 시간/거리/고도 매핑.

### 3. Forecast/Weather Card

- 메인 날씨 카드: 출발 지점, 정상 도착 시점, 하산 시점의 시간별 예보를 제공한다.
- 정상 예보: 코스 소요시간 이후 정상 기준 예측 날씨를 사용한다.
- 하산 예보: 등산 소요시간 이후 지표면 기준 예측 날씨를 사용한다.
- 산악활동지수: 기온, 습도, 강수, 풍속, 일교차와 특보를 반영해 계산한다.
- 한줄 요약: 예보와 보정값을 기반으로 추천/주의 코멘트를 제공한다.
- 고도 보정: 표준기온감률과 Deacon 방정식으로 기온/풍속 이론값을 계산한다.
- Harness 대상: `/card/mountain`, `/card/mountain/{id}/course`, `/card/course/{id}`, `/card/course/{id}/forecast`, 고도 보정, 결측 예보.

### 4. Forecast Worker/KMA

- KMA 초단기/단기/산악 예보를 주기적으로 수집한다.
- 격자/산/코스 기준으로 forecast, daily temperature, sun time을 MySQL에 저장한다.
- API 조회 속도를 위해 Redis에 코스/산 예보 캐시를 쓴다.
- 시작 시 초기 적재와 스케줄 적재를 모두 지원한다.
- 실패 시 배치 단위 로그와 재시도 가능한 실패 지점을 남긴다.
- Harness 대상: API 응답 매핑, reader/processor/writer, Redis TTL, 중복 실행/재실행, 빈 응답.

### 5. Report/Interaction

- 제보 작성: 로그인 사용자가 courseId, type(WEATHER/SAFE), content, keyword, imageFile을 등록한다.
- 위치/권한/촬영시간 검증은 클라이언트 요구사항이지만 서버는 필수 입력, 타입, 파일 존재, 코스 존재를 검증한다.
- 제보 목록: 코스별 최신순, 타입별, 키워드별, 커서 기반 페이징으로 조회한다.
- 키워드: weather/rain/etcetera 그룹을 조회한다.
- 좋아요: 리포트별 사용자 좋아요를 토글하고 목록에 likeCount/isLiked를 포함한다.
- 내 활동: 내가 쓴 제보, 내가 좋아요한 제보를 조회한다.
- Harness 대상: multipart 작성, 키워드 필터, 커서 페이징, 좋아요 토글 멱등성, 인증 유무별 isLiked.

### 6. Card History

- 로그인 사용자가 코스 예보 카드를 생성/조회하면 courseId와 startDateTime 이력을 upsert한다.
- 마이페이지 최근 본 등산 일정은 최대 5개를 최신순으로 제공한다.
- 동일 코스 재조회 시 기존 이력을 갱신한다.
- Harness 대상: upsert, 최신순 제한, 사용자별 격리.

### 7. Image/S3

- 리포트 이미지와 프로필 이미지를 업로드하고 URL을 도메인 엔티티에 연결한다.
- 이미지 메타데이터는 Image 도메인에서 관리한다.
- S3 장애 시 도메인 저장과 이미지 저장의 실패 경계를 명확히 한다.
- Harness 대상: 업로드 성공, 파일 없음, S3 실패, 저장 URL 매핑.

### 8. Safety/Alert

- 안전 정보는 산/코스 기준 최신순으로 조회한다.
- 코스 안전 정보가 없으면 산 안전 정보로 fallback하고, 둘 다 없으면 빈 상태 메시지를 반환한다.
- 알림은 선택한 일정/코스에 신규 제보 또는 안전 정보가 생기면 알림 탭에서 확인 가능해야 한다.
- 현재 소스 구현에는 명확한 완성 도메인이 부족하므로 후순위 신규 구현으로 분리한다.
- Harness 대상: 안전 정보 fallback, 알림 생성 조건, 읽음/미읽음 상태.

## Harness Document Contract

- 각 도메인 하네스는 `given data`, `when API/batch runs`, `then observable result` 형식으로 작성한다.
- API 하네스는 HTTP status, response shape, auth requirement, DB side effect를 포함한다.
- Worker 하네스는 input fixture, external API stub, DB/Redis expected state를 포함한다.
- 문서와 구현이 충돌하면 `BE_MIGRATION_TODO.md`를 먼저 갱신하고 구현한다.

## Priority

1. User/Auth 기본 검증과 JWT 보호 API.
2. Mountain/Course 조회와 FE-compatible card API.
3. Forecast Worker의 KMA 수집, JDBC 저장, Redis 캐시.
4. Weather Card 계산/고도 보정/추천 코멘트.
5. Report/Like/CardHistory와 S3 이미지.
6. Safety/Alert 신규 도메인.
