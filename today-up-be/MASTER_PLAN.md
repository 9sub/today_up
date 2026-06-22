# Master Plan

목표: `Team6-6CanDoIt/backend`의 기능을 `today-up-be` 4모듈 구조로 이식하고, 기능별 하네스가 가능한 요구사항/검증 단위를 확보한다.

## Guardrails

- Gradle 모듈은 `app-common`, `app-domain`, `app-api`, `app-worker`만 유지한다.
- 신규 기능은 mock API가 아니라 실제 도메인/API/worker 경로에 붙인다.
- FE 호환 경로는 유지한다: `/user`, `/card`, `/card/interaction`.
- 구현 완료 기준은 관련 테스트 또는 하네스 통과와 문서 체크리스트 갱신이다.

## Phase 0. Baseline

- [ ] `./gradlew test` 현재 상태를 확인한다.
- [ ] Docker/Testcontainers 요구사항과 실패 원인을 기록한다.
- [ ] FE가 실제로 호출하는 API 목록을 고정한다.
- [ ] `DOMAIN_HARNESS_REQUIREMENTS.md`와 `BE_MIGRATION_TODO.md`의 우선순위를 맞춘다.

## Phase 1. User/Auth

- [ ] 소스 `UserApi`, `SignUseCase`, checker를 4모듈 구조로 이식한다.
- [ ] loginId/nickname/password 검증과 중복 체크 API를 완성한다.
- [ ] JWT argument resolver 또는 동등한 인증 주입 방식을 완성한다.
- [ ] 프로필 조회, 닉네임 변경, 프로필 이미지 변경을 연결한다.
- [ ] 인증/검증 실패 테스트를 추가한다.

## Phase 2. Mountain/Course

- [ ] 소스 Mountain domain model, mapper, adapter, JDBC repository를 `app-domain`에 맞게 접는다.
- [ ] 산 카드, 산별 코스, 코스 카드 API를 실제 DB 조회로 전환한다.
- [ ] 코스 포인트, 거리, 소요시간, 고도, 이미지 URL 매핑을 검증한다.
- [ ] 없는 산/코스 예외를 공통 예외 포맷에 맞춘다.

## Phase 3. Forecast Worker

- [ ] KMA 공통 caller와 초단기/단기/산악 caller를 `app-worker`에 정리한다.
- [ ] Forecast mapper와 enum/code mapping을 이식한다.
- [ ] 초단기/단기/산악 reader/processor/writer를 JDBC/Redis까지 연결한다.
- [ ] startup job과 scheduled job의 중복 실행 정책을 확정한다.
- [ ] KMA stub 기반 worker 하네스를 만든다.

## Phase 4. Weather Card API

- [ ] Forecast/Mountain/Grid 유스케이스를 API 조회 경로에 연결한다.
- [ ] `/card/course/{courseId}/forecast` 응답 DTO를 소스와 FE 타입에 맞춘다.
- [ ] 산악활동지수, 체감온도, 고도 보정, 추천 코멘트를 `app-common` 유틸로 정리한다.
- [ ] 결측 예보와 날짜 범위 초과 예외를 정의한다.
- [ ] Weather card API 테스트와 계산 단위 테스트를 추가한다.

## Phase 5. Report/Like/History/Image

- [ ] interaction domain(entity, keyword, report, like, history)을 `app-domain`에 이식한다.
- [ ] Querydsl repository와 커서 페이징을 연결한다.
- [ ] report 작성 multipart API와 S3 업로드를 `app-api`에 연결한다.
- [ ] 좋아요 토글, 키워드 조회, 내 제보, 좋아요 목록, 최근 본 이력을 구현한다.
- [ ] multipart, 페이징, like toggle, user isolation 하네스를 만든다.

## Phase 6. Safety/Alert

- [ ] 안전 정보 데이터 출처와 저장 모델을 확정한다.
- [ ] 산/코스 fallback 조회 API를 설계한다.
- [ ] 신규 제보/안전 정보 기반 알림 모델을 설계한다.
- [ ] 읽음/미읽음, 알림 시간 설정, 상세 이동 기준을 구현한다.

## Phase 7. Cleanup

- [ ] Redis/S3/Querydsl/Testcontainers 설정을 profile별로 정리한다.
- [ ] Prometheus/Grafana dashboard가 API, worker, MySQL, container 지표를 scrape하는지 확인한다.
- [ ] `ddl-auto: update` 의존을 제거하고 운영 profile을 분리한다.
- [ ] mock API와 실제 API의 경계를 문서화한다.
- [ ] `BE_MIGRATION_TODO.md` 완료 항목을 갱신한다.
- [ ] 전체 `./gradlew test`와 필요한 worker 하네스를 실행한다.

## Suggested Harness Order

1. API smoke: auth, mountain/course, weather card, report list.
2. Domain unit: validators, activity index, altitude adjustment, keyword filter.
3. Worker integration: KMA stub to MySQL/Redis.
4. End-to-end: sign in, choose course, get forecast, upsert history, create report, like report.
